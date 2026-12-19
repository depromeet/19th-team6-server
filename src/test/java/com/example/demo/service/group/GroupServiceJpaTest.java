package com.example.demo.service.group;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.demo.dto.group.GroupCreateRequest;
import com.example.demo.dto.group.GroupDetailResponse;
import com.example.demo.dto.group.GroupFilter;
import com.example.demo.dto.group.GroupMemberResponse;
import com.example.demo.dto.group.GroupSettingsRequest;
import com.example.demo.dto.group.GroupSettingsResponse;
import com.example.demo.dto.group.GroupSummaryResponse;
import com.example.demo.dto.group.GroupUpdateRequest;
import com.example.demo.entity.group.ChatMessage;
import com.example.demo.entity.group.GroupRoom;
import com.example.demo.entity.group.MessageType;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.Provider;
import com.example.demo.entity.shouldibuy.ShouldIBuyDecision;
import com.example.demo.entity.shouldibuy.ShouldIBuyPost;
import com.example.demo.entity.shouldibuy.ShouldIBuyShare;
import com.example.demo.entity.shouldibuy.ShouldIBuyType;
import com.example.demo.exception.group.GroupErrorCode;
import com.example.demo.global.config.JpaAuditingConfig;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.exception.ErrorCode;
import com.example.demo.repository.group.ChatMessageRepository;
import com.example.demo.repository.member.MemberRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 실제 DB(H2)에서 그룹 생성 · 입장 · 목록 · 나가기를 검증한다.
 * 동시 입장은 실제 커밋 순서가 중요하므로 테스트 트랜잭션 없이 실행하고 직접 정리한다.
 */
@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({GroupService.class, GroupMemberValidator.class, InviteCodeGenerator.class, ChatMessageRecorder.class,
        ChatMessageAssembler.class, JpaAuditingConfig.class,
        GroupServiceJpaTest.FixedClockConfig.class})
class GroupServiceJpaTest {

    /** 2026-12-18 12:00 (KST) */
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 18, 12, 0);

    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-12-18T03:00:00Z"), ZoneId.of("Asia/Seoul"));
        }
    }

    @Autowired
    private GroupService groupService;
    @Autowired
    private MemberRepository memberRepository;
    @Autowired
    private ChatMessageRepository chatMessageRepository;
    @Autowired
    private EntityManager em;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @Autowired
    private EntityManagerFactory entityManagerFactory;

    private TransactionTemplate tx;
    private Long ownerId;
    private Long friendId;
    private Long strangerId;

    @BeforeEach
    void setUp() {
        tx = new TransactionTemplate(transactionManager);
        ownerId = newMember("owner");
        friendId = newMember("friend");
        strangerId = newMember("stranger");
    }

    @AfterEach
    void tearDown() {
        for (String table : List.of("should_i_buy_share", "should_i_buy_post", "chat_message", "group_member",
                "group_room", "member")) {
            jdbcTemplate.update("delete from " + table);
        }
    }

    @Test
    void 방을_만들면_자동_가입되고_GROUP_CREATED_메시지가_남는다() {
        GroupDetailResponse group = groupService.create(ownerId, new GroupCreateRequest("  우리의 절약방 ", null));

        assertThat(group.name()).isEqualTo("우리의 절약방");
        assertThat(group.inviteCode()).matches("^[A-Z]{4}[0-9]{4}$");
        assertThat(group.members()).extracting(GroupMemberResponse::memberId).containsExactly(ownerId);
        assertThat(group.mySettings()).isEqualTo(new GroupSettingsResponse(true, true));
        assertThat(messageTypes(group.id())).containsExactly(MessageType.GROUP_CREATED);
        assertThat(summary(ownerId, group.id()).unreadCount()).isZero();
    }

    @Test
    void 초대코드는_소문자_하이픈_공백을_허용하고_MEMBER_JOINED를_남긴다() {
        GroupDetailResponse group = groupService.create(ownerId, new GroupCreateRequest("방", null));
        String code = group.inviteCode();
        String typed = " " + code.substring(0, 4).toLowerCase() + "-" + code.substring(4) + " ";

        GroupDetailResponse joined = groupService.join(friendId, typed);

        assertThat(joined.id()).isEqualTo(group.id());
        assertThat(joined.members()).extracting(GroupMemberResponse::memberId).containsExactly(friendId, ownerId);
        assertThat(joined.members().get(0).isMe()).isTrue();
        assertThat(messageTypes(group.id())).containsExactly(MessageType.GROUP_CREATED, MessageType.MEMBER_JOINED);
    }

    @Test
    void 없는_초대코드는_404_이미_멤버면_409() {
        GroupDetailResponse group = groupService.create(ownerId, new GroupCreateRequest("방", null));

        assertError(() -> groupService.join(friendId, "ZZZZ0000"), GroupErrorCode.INVITE_CODE_NOT_FOUND);
        assertError(() -> groupService.join(friendId, "잘못된코드"), GroupErrorCode.INVITE_CODE_NOT_FOUND);
        assertError(() -> groupService.join(ownerId, group.inviteCode()), GroupErrorCode.ALREADY_GROUP_MEMBER);
    }

    @Test
    void 같은_회원이_동시에_입장하면_한_번만_성공하고_나머지는_409() throws Exception {
        GroupDetailResponse group = groupService.create(ownerId, new GroupCreateRequest("방", null));

        List<Throwable> failures = runConcurrently(5, i -> groupService.join(friendId, group.inviteCode()));

        assertThat(failures).hasSize(4).allSatisfy(failure -> assertThat(failure)
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(GroupErrorCode.ALREADY_GROUP_MEMBER));
        assertThat(groupService.getDetail(group.id(), ownerId).memberCount()).isEqualTo(2);
        assertThat(messageTypes(group.id())).containsExactly(MessageType.GROUP_CREATED, MessageType.MEMBER_JOINED);
    }

    @Test
    void 여러_회원이_동시에_입장하면_모두_들어온다() throws Exception {
        GroupDetailResponse group = groupService.create(ownerId, new GroupCreateRequest("방", null));
        List<Long> memberIds = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            memberIds.add(newMember("concurrent-" + i));
        }

        List<Throwable> failures = runConcurrently(5, i -> groupService.join(memberIds.get(i), group.inviteCode()));

        assertThat(failures).isEmpty();
        assertThat(groupService.getDetail(group.id(), ownerId).memberCount()).isEqualTo(6);
    }

    @Test
    void 멤버가_아니면_403_그룹이_없으면_404() {
        Long groupId = groupService.create(ownerId, new GroupCreateRequest("방", null)).id();

        assertError(() -> groupService.getDetail(groupId, strangerId), GroupErrorCode.NOT_GROUP_MEMBER);
        assertError(() -> groupService.update(groupId, strangerId, new GroupUpdateRequest("새 이름", null)),
                GroupErrorCode.NOT_GROUP_MEMBER);
        assertError(() -> groupService.updateSettings(groupId, strangerId, new GroupSettingsRequest(false, null)),
                GroupErrorCode.NOT_GROUP_MEMBER);
        assertError(() -> groupService.leave(groupId, strangerId), GroupErrorCode.NOT_GROUP_MEMBER);
        assertError(() -> groupService.getDetail(groupId + 999, ownerId), GroupErrorCode.GROUP_NOT_FOUND);
        assertThat(groupService.getGroups(strangerId, GroupFilter.ALL)).isEmpty();
    }

    @Test
    void 안_읽은_수는_내가_읽은_뒤_다른_사람이_보낸_메시지만_센다() {
        GroupDetailResponse group = groupService.create(ownerId, new GroupCreateRequest("방", null));
        sendText(group.id(), ownerId, "들어오기 전 대화");
        groupService.join(friendId, group.inviteCode());

        // 친구: 들어오기 전 대화와 자기 입장 메시지는 안 읽은 수에 없다
        assertThat(summary(friendId, group.id()).unreadCount()).isZero();
        // 방장: 친구 입장 메시지 1
        assertThat(summary(ownerId, group.id()).unreadCount()).isEqualTo(1);

        sendText(group.id(), friendId, "안녕");
        sendText(group.id(), friendId, "반가워");
        sendText(group.id(), ownerId, "어서와");

        assertThat(summary(ownerId, group.id()).unreadCount()).isEqualTo(3);   // 입장 + 친구 메시지 2, 내 메시지 제외
        assertThat(summary(friendId, group.id()).unreadCount()).isEqualTo(1);  // 방장의 "어서와"만, 내 메시지 제외
    }

    @Test
    void 목록은_마지막_메시지_최신순이고_필터가_적용된다() {
        Long quiet = groupService.create(ownerId, new GroupCreateRequest("조용한 방", null)).id();
        GroupDetailResponse voting = groupService.create(ownerId, new GroupCreateRequest("투표 방", null));
        Long chatty = groupService.create(ownerId, new GroupCreateRequest("수다 방", null)).id();
        groupService.join(friendId, voting.inviteCode());
        shareShouldIBuy(voting.id(), friendId, NOW.plusHours(1), false);   // 진행 중
        shareShouldIBuy(chatty, ownerId, NOW.minusHours(1), false);        // 마감 시간 지남
        shareShouldIBuy(quiet, ownerId, NOW.plusHours(1), true);           // 마감됨
        sendText(chatty, ownerId, "마지막 메시지");

        List<GroupSummaryResponse> all = groupService.getGroups(ownerId, GroupFilter.ALL);
        assertThat(all).extracting(GroupSummaryResponse::id).containsExactly(chatty, voting.id(), quiet);
        assertThat(all.get(0).lastMessage().content()).isEqualTo("마지막 메시지");
        assertThat(all.get(1).lastMessage().type()).isEqualTo(MessageType.MEMBER_JOINED);
        assertThat(all.get(1).lastMessage().senderId()).isEqualTo(friendId);
        assertThat(all.get(1).memberCount()).isEqualTo(2);

        assertThat(groupService.getGroups(ownerId, GroupFilter.VOTING))
                .extracting(GroupSummaryResponse::id).containsExactly(voting.id());
        assertThat(groupService.getGroups(ownerId, GroupFilter.UNREAD))
                .extracting(GroupSummaryResponse::id).containsExactly(voting.id());
    }

    @Test
    void 목록_쿼리_수는_그룹_수와_상관없다() {
        GroupDetailResponse first = groupService.create(ownerId, new GroupCreateRequest("방1", null));
        groupService.join(friendId, first.inviteCode());
        long oneGroup = countQueries(() -> groupService.getGroups(ownerId, GroupFilter.ALL));

        for (int i = 0; i < 4; i++) {
            GroupDetailResponse group = groupService.create(ownerId, new GroupCreateRequest("방" + i, null));
            groupService.join(friendId, group.inviteCode());
            sendText(group.id(), friendId, "메시지" + i);
            shareShouldIBuy(group.id(), friendId, NOW.plusHours(1), false);
        }
        long fiveGroups = countQueries(() -> groupService.getGroups(ownerId, GroupFilter.ALL));

        assertThat(fiveGroups).isEqualTo(oneGroup).isLessThanOrEqualTo(4);
    }

    @Test
    void 나가면_MEMBER_LEFT가_남고_보낸_메시지는_유지되며_다시_들어올_수_있다() {
        GroupDetailResponse group = groupService.create(ownerId, new GroupCreateRequest("방", null));
        groupService.join(friendId, group.inviteCode());
        sendText(group.id(), friendId, "나가기 전 메시지");
        groupService.updateSettings(group.id(), friendId, new GroupSettingsRequest(false, false));

        groupService.leave(group.id(), friendId);

        assertError(() -> groupService.getDetail(group.id(), friendId), GroupErrorCode.NOT_GROUP_MEMBER);
        assertThat(groupService.getGroups(friendId, GroupFilter.ALL)).isEmpty();
        assertThat(messageTypes(group.id())).containsExactly(MessageType.GROUP_CREATED, MessageType.MEMBER_JOINED,
                MessageType.TEXT, MessageType.MEMBER_LEFT);

        sendText(group.id(), ownerId, "나간 사이 메시지");
        GroupDetailResponse rejoined = groupService.join(friendId, group.inviteCode());

        assertThat(rejoined.memberCount()).isEqualTo(2);
        assertThat(rejoined.mySettings()).isEqualTo(new GroupSettingsResponse(true, true));
        assertThat(summary(friendId, group.id()).unreadCount()).isZero();
        assertThat(messageTypes(group.id())).endsWith(MessageType.MEMBER_LEFT, MessageType.TEXT,
                MessageType.MEMBER_JOINED);
    }

    @Test
    void 멤버는_이름과_썸네일을_바꾸고_썸네일을_기본으로_되돌릴_수_있다() {
        GroupDetailResponse group = groupService.create(ownerId, new GroupCreateRequest("방", "https://thumb"));
        groupService.join(friendId, group.inviteCode());

        GroupDetailResponse updated = groupService.update(group.id(), friendId, new GroupUpdateRequest("새 방", null));

        assertThat(updated.name()).isEqualTo("새 방");
        assertThat(updated.thumbnailUrl()).isNull();
    }

    @Test
    void 설정은_보낸_값만_바뀐다() {
        Long groupId = groupService.create(ownerId, new GroupCreateRequest("방", null)).id();

        assertThat(groupService.updateSettings(groupId, ownerId, new GroupSettingsRequest(false, null)))
                .isEqualTo(new GroupSettingsResponse(false, true));
        assertThat(groupService.updateSettings(groupId, ownerId, new GroupSettingsRequest(null, false)))
                .isEqualTo(new GroupSettingsResponse(false, false));
        assertThat(groupService.getDetail(groupId, ownerId).mySettings())
                .isEqualTo(new GroupSettingsResponse(false, false));
    }

    // ---- helpers ----

    private long countQueries(Runnable action) {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        action.run();
        return statistics.getPrepareStatementCount();
    }

    private Long newMember(String providerId) {
        return memberRepository.save(Member.create(Provider.KAKAO, providerId, providerId, null)).getId();
    }

    private GroupSummaryResponse summary(Long memberId, Long groupId) {
        return groupService.getGroups(memberId, GroupFilter.ALL).stream()
                .filter(group -> group.id().equals(groupId))
                .findFirst()
                .orElseThrow();
    }

    private List<MessageType> messageTypes(Long groupId) {
        return chatMessageRepository.findAll().stream()
                .filter(message -> message.getGroup().getId().equals(groupId))
                .sorted((a, b) -> Long.compare(a.getId(), b.getId()))
                .map(ChatMessage::getType)
                .toList();
    }

    private void sendText(Long groupId, Long senderId, String content) {
        tx.executeWithoutResult(status -> em.persist(
                ChatMessage.text(em.find(GroupRoom.class, groupId), em.find(Member.class, senderId), content)));
    }

    private void shareShouldIBuy(Long groupId, Long authorId, LocalDateTime closesAt, boolean closed) {
        tx.executeWithoutResult(status -> {
            ShouldIBuyPost post = ShouldIBuyPost.builder()
                    .author(em.find(Member.class, authorId))
                    .type(ShouldIBuyType.BUY_OR_NOT)
                    .title("살까")
                    .closesAt(closesAt)
                    .build();
            em.persist(post);
            if (closed) {
                post.close(ShouldIBuyDecision.NOT_BUY, null, null, NOW);
            }
            em.persist(ShouldIBuyShare.create(post, em.find(GroupRoom.class, groupId)));
        });
    }

    private interface IndexedTask {
        void run(int index) throws Exception;
    }

    /** 동시에 시작해서 실패한 작업의 예외를 모은다. */
    private List<Throwable> runConcurrently(int threads, IndexedTask task) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            int index = i;
            futures.add(executor.submit(() -> {
                start.await();
                task.run(index);
                return null;
            }));
        }
        start.countDown();
        List<Throwable> failures = new ArrayList<>();
        for (Future<?> future : futures) {
            try {
                future.get(10, TimeUnit.SECONDS);
            } catch (ExecutionException e) {
                failures.add(e.getCause());
            }
        }
        executor.shutdown();
        return failures;
    }

    private static void assertError(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(expected);
    }
}
