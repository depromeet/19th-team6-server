package com.example.demo.service.transaction;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.demo.dto.group.ChatMessageResponse;
import com.example.demo.dto.group.SharedTransactionResponse;
import com.example.demo.dto.group.TransactionShareRequest;
import com.example.demo.dto.transaction.SharedGroupResponse;
import com.example.demo.dto.transaction.TransactionRequest;
import com.example.demo.dto.transaction.TransactionResponse;
import com.example.demo.dto.transaction.TransactionUpdateRequest;
import com.example.demo.entity.group.GroupMember;
import com.example.demo.entity.group.GroupRoom;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.Provider;
import com.example.demo.entity.transaction.TransactionCategory;
import com.example.demo.entity.transaction.TransactionType;
import com.example.demo.exception.group.GroupErrorCode;
import com.example.demo.global.config.JpaAuditingConfig;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.exception.ErrorCode;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.service.group.ChatMessageAssembler;
import com.example.demo.service.group.ChatMessageRecorder;
import com.example.demo.service.group.ChatMessageService;
import com.example.demo.service.group.GroupMemberValidator;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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
 * 실제 DB(H2)에서 내역의 공유 그룹(sharedGroups) 응답과 내역 수정의 groupIds 규칙을 검증한다.
 * 요약 행 생성이 REQUIRES_NEW 라 테스트 트랜잭션 없이 실행하고 직접 정리한다.
 */
@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({TransactionService.class, CategoryService.class, SummaryService.class, SummaryRowCreator.class,
        ChatMessageService.class, ChatMessageAssembler.class, ChatMessageRecorder.class, GroupMemberValidator.class,
        JpaAuditingConfig.class, TransactionShareEditJpaTest.FixedClockConfig.class})
class TransactionShareEditJpaTest {

    private static final LocalDate DEC_18 = LocalDate.of(2026, 12, 18);
    private static final YearMonth DECEMBER = YearMonth.of(2026, 12);

    @TestConfiguration
    static class FixedClockConfig {
        @Bean
        Clock clock() {
            return Clock.fixed(Instant.parse("2026-12-18T03:00:00Z"), ZoneId.of("Asia/Seoul"));
        }
    }

    @Autowired
    private TransactionService transactionService;
    @Autowired
    private ChatMessageService chatMessageService;
    @Autowired
    private MemberRepository memberRepository;
    @Autowired
    private EntityManager em;
    @Autowired
    private EntityManagerFactory entityManagerFactory;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private final AtomicInteger inviteSeq = new AtomicInteger();
    private TransactionTemplate tx;
    private Long meId;
    private Long strangerId;
    private Long foodId;
    private Long salaryId;
    private Long groupA;
    private Long groupB;
    private Long groupC;

    @BeforeEach
    void setUp() {
        tx = new TransactionTemplate(transactionManager);
        meId = memberRepository.save(Member.create(Provider.KAKAO, "me", "나", null)).getId();
        strangerId = memberRepository.save(Member.create(Provider.KAKAO, "stranger", "남", null)).getId();
        tx.executeWithoutResult(status -> {
            TransactionCategory food = TransactionCategory.createDefault("식비", "food", TransactionType.EXPENSE, 1);
            TransactionCategory salary = TransactionCategory.createDefault("월급", "salary", TransactionType.INCOME, 1);
            em.persist(food);
            em.persist(salary);
            foodId = food.getId();
            salaryId = salary.getId();
        });
        // 일부러 id 순서와 다른 이름 순서로 만든다
        groupA = newGroup(meId, "우리의 절약방", "https://img/a.png");
        groupB = newGroup(meId, "가계부 스터디", null);
        groupC = newGroup(meId, "세번째 방", "https://img/c.png");
    }

    @AfterEach
    void tearDown() {
        for (String table : List.of("transaction_share", "chat_message_transaction", "chat_message", "transactions",
                "daily_summary", "monthly_summary", "transaction_category", "group_member", "group_room", "member")) {
            jdbcTemplate.update("delete from " + table);
        }
    }

    // ---- sharedGroups 응답 ----

    @Test
    void 공유하면_목록_조회에_공유_그룹이_그룹_id_순으로_오고_등록_응답은_빈_배열이다() {
        TransactionResponse created = transactionService.create(meId, expenseRequest("학식", 5500));
        assertThat(created.sharedGroups()).isEmpty();
        Long other = expense("커피", 4500);

        share(created.id(), groupB, groupA);

        List<TransactionResponse> transactions = transactionService.getMonthly(meId, DECEMBER).transactions();
        TransactionResponse lunch = transactions.stream().filter(t -> t.id().equals(created.id())).findFirst()
                .orElseThrow();
        assertThat(lunch.sharedGroups()).containsExactly(
                new SharedGroupResponse(groupA, "우리의 절약방", "https://img/a.png"),
                new SharedGroupResponse(groupB, "가계부 스터디", null));
        assertThat(transactions.stream().filter(t -> t.id().equals(other)).findFirst().orElseThrow().sharedGroups())
                .isEmpty();
    }

    @Test
    void groupIds가_null이면_공유_그룹은_그대로이고_카드도_보내지_않는다() {
        Long lunch = expense("학식", 5500);
        share(lunch, groupA, groupB);
        long cards = cardCount();

        TransactionResponse updated = transactionService.update(meId, lunch, updateRequest(lunch, "점심", null));

        assertThat(groupIds(updated)).containsExactly(groupA, groupB);
        assertThat(updated.content()).isEqualTo("점심");
        assertThat(cardCount()).isEqualTo(cards);
        assertThat(shareCount(lunch)).isEqualTo(2);
    }

    @Test
    void 빈_배열이면_공유를_전부_해제하고_그_그룹_카드에서_내역이_빠진다() {
        Long lunch = expense("학식", 5500);
        share(lunch, groupA, groupB);

        TransactionResponse updated = transactionService.update(meId, lunch, updateRequest(lunch, "학식", List.of()));

        assertThat(updated.sharedGroups()).isEmpty();
        assertThat(shareCount(lunch)).isZero();
        assertThat(lastCard(groupA).transactionCard().deleted()).isTrue();
        assertThat(lastCard(groupB).transactionCard().deleted()).isTrue();
    }

    @Test
    void 새로_추가된_그룹에만_카드를_보내고_공유_행을_만든다() {
        Long lunch = expense("학식", 5500);
        share(lunch, groupA);
        long cardsInA = cardCount(groupA);

        TransactionResponse updated = transactionService.update(meId, lunch,
                updateRequest(lunch, "학식", List.of(groupC, groupA, groupC)));

        assertThat(groupIds(updated)).containsExactly(groupA, groupC);
        assertThat(cardCount(groupA)).isEqualTo(cardsInA);
        assertThat(cardCount(groupB)).isZero();
        assertThat(cardCount(groupC)).isEqualTo(1);
        assertThat(itemIds(lastCard(groupC))).containsExactly(lunch);
        assertThat(shareCount(lunch)).isEqualTo(2);
    }

    @Test
    void 빠진_그룹은_공유_행을_지우고_그_그룹_카드에서_이_내역만_뺀다() {
        Long lunch = expense("학식", 5500);
        Long coffee = expense("커피", 4500);
        chatMessageService.shareTransactionsToGroups(meId, new TransactionShareRequest(List.of(
                new TransactionShareRequest.Item(lunch, List.of(groupA, groupB)),
                new TransactionShareRequest.Item(coffee, List.of(groupB)))));

        TransactionResponse updated = transactionService.update(meId, lunch,
                updateRequest(lunch, "학식", List.of(groupA)));

        assertThat(groupIds(updated)).containsExactly(groupA);
        assertThat(count("select count(*) from transaction_share where transaction_id = ? and group_id = ?",
                lunch, groupB)).isZero();
        ChatMessageResponse cardInB = lastCard(groupB);
        assertThat(cardInB.transactionCard().deleted()).isFalse();
        assertThat(itemIds(cardInB)).containsExactly(coffee);
        assertThat(itemIds(lastCard(groupA))).containsExactly(lunch);
    }

    @Test
    void 내가_속하지_않은_그룹이면_403이고_아무것도_바뀌지_않는다() {
        Long strangerGroup = newGroup(strangerId, "남의 방", null);
        Long lunch = expense("학식", 5500);
        share(lunch, groupA);
        long cards = cardCount();

        assertError(() -> transactionService.update(meId, lunch,
                updateRequest(lunch, "바뀜", List.of(groupB, strangerGroup))), GroupErrorCode.NOT_GROUP_MEMBER);

        assertThat(cardCount()).isEqualTo(cards);
        assertThat(shareCount(lunch)).isEqualTo(1);
        assertThat(jdbcTemplate.queryForObject("select content from transactions where id = ?", String.class, lunch))
                .isEqualTo("학식");
    }

    @Test
    void 수입_내역에_그룹을_고르면_400이고_빈_배열은_해제만_한다() {
        Long refund = expense("환불", 5000);
        share(refund, groupA);

        assertError(() -> transactionService.update(meId, refund,
                        new TransactionUpdateRequest(TransactionType.INCOME, salaryId, "환불", 5000, DEC_18,
                                List.of(groupA))),
                GroupErrorCode.ONLY_EXPENSE_SHAREABLE);
        assertThat(shareCount(refund)).isEqualTo(1);

        TransactionResponse updated = transactionService.update(meId, refund,
                new TransactionUpdateRequest(TransactionType.INCOME, salaryId, "환불", 5000, DEC_18, List.of()));
        assertThat(updated.type()).isEqualTo(TransactionType.INCOME);
        assertThat(updated.sharedGroups()).isEmpty();
    }

    @Test
    void 나간_그룹은_응답에서_빠지고_수정해도_그_공유는_건드리지_않는다() {
        Long lunch = expense("학식", 5500);
        share(lunch, groupA, groupB);
        jdbcTemplate.update("delete from group_member where group_id = ? and member_id = ?", groupB, meId);

        assertThat(groupIds(monthlyItem(lunch))).containsExactly(groupA);

        TransactionResponse updated = transactionService.update(meId, lunch,
                updateRequest(lunch, "학식", List.of(groupA)));
        assertThat(groupIds(updated)).containsExactly(groupA);
        assertThat(shareCount(lunch)).isEqualTo(2);
        assertError(() -> transactionService.update(meId, lunch, updateRequest(lunch, "학식", List.of(groupB))),
                GroupErrorCode.NOT_GROUP_MEMBER);
    }

    // ---- N+1 ----

    @Test
    void 목록_조회_쿼리_수는_내역_수와_공유_그룹_수와_상관없다() {
        share(expense("학식0", 1000), groupA);
        long few = countQueries(() -> transactionService.getMonthly(meId, DECEMBER));

        for (int i = 1; i <= 5; i++) {
            share(expense("학식" + i, 1000 + i), groupA, groupB, groupC);
        }
        long many = countQueries(() -> transactionService.getMonthly(meId, DECEMBER));

        assertThat(transactionService.getMonthly(meId, DECEMBER).transactions())
                .hasSize(6)
                .allSatisfy(t -> assertThat(t.sharedGroups()).isNotEmpty());
        assertThat(many).isEqualTo(few);
    }

    // ---- helpers ----

    private Long newGroup(Long ownerId, String name, String thumbnailUrl) {
        return tx.execute(status -> {
            GroupRoom group = GroupRoom.create(name, thumbnailUrl, "CODE" + inviteSeq.incrementAndGet());
            em.persist(group);
            em.persist(GroupMember.create(group, em.find(Member.class, ownerId)));
            return group.getId();
        });
    }

    private TransactionRequest expenseRequest(String content, int amount) {
        return new TransactionRequest(TransactionType.EXPENSE, foodId, content, amount, DEC_18);
    }

    private Long expense(String content, int amount) {
        return transactionService.create(meId, expenseRequest(content, amount)).id();
    }

    private TransactionUpdateRequest updateRequest(Long transactionId, String content, List<Long> groupIds) {
        int amount = jdbcTemplate.queryForObject("select amount from transactions where id = ?", Integer.class,
                transactionId);
        return new TransactionUpdateRequest(TransactionType.EXPENSE, foodId, content, amount, DEC_18, groupIds);
    }

    /** POST /transactions/share 와 같은 경로로 공유 */
    private void share(Long transactionId, Long... groupIds) {
        chatMessageService.shareTransactionsToGroups(meId, new TransactionShareRequest(List.of(
                new TransactionShareRequest.Item(transactionId, List.of(groupIds)))));
    }

    private TransactionResponse monthlyItem(Long transactionId) {
        return transactionService.getMonthly(meId, DECEMBER).transactions().stream()
                .filter(t -> t.id().equals(transactionId)).findFirst().orElseThrow();
    }

    private ChatMessageResponse lastCard(Long groupId) {
        List<ChatMessageResponse> messages = chatMessageService.getMessages(groupId, meId, null, null, 1).messages();
        return messages.get(messages.size() - 1);
    }

    private static List<Long> groupIds(TransactionResponse response) {
        return response.sharedGroups().stream().map(SharedGroupResponse::groupId).toList();
    }

    private static List<Long> itemIds(ChatMessageResponse card) {
        return card.transactionCard().items().stream().map(SharedTransactionResponse::transactionId).toList();
    }

    private long cardCount() {
        return count("select count(*) from chat_message where type = 'TRANSACTION'");
    }

    private long cardCount(Long groupId) {
        return count("select count(*) from chat_message where type = 'TRANSACTION' and group_id = ?", groupId);
    }

    private long shareCount(Long transactionId) {
        return count("select count(*) from transaction_share where transaction_id = ?", transactionId);
    }

    private long count(String sql, Object... args) {
        return jdbcTemplate.queryForObject(sql, Long.class, args);
    }

    private long countQueries(Runnable action) {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        action.run();
        return statistics.getPrepareStatementCount();
    }

    private static void assertError(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run).satisfies(e -> {
            assertThat(e).isInstanceOf(BusinessException.class);
            assertThat(((BusinessException) e).getErrorCode()).isEqualTo(expected);
        });
    }
}
