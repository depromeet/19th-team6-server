package com.example.demo.service.shouldibuy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.demo.dto.shouldibuy.DecisionOutcome;
import com.example.demo.dto.shouldibuy.DecisionRequest;
import com.example.demo.dto.shouldibuy.GroupShouldIBuyFilter;
import com.example.demo.dto.shouldibuy.ShouldIBuyCreateRequest;
import com.example.demo.dto.shouldibuy.ShouldIBuyDetailResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyDuration;
import com.example.demo.dto.shouldibuy.ShouldIBuyResultBannerResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyGroupResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyListResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyProductRequest;
import com.example.demo.dto.shouldibuy.ShouldIBuyProductResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyProductUpdateRequest;
import com.example.demo.dto.shouldibuy.ShouldIBuyState;
import com.example.demo.dto.shouldibuy.ShouldIBuySummaryResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyUpdateRequest;
import com.example.demo.dto.shouldibuy.VoteChoice;
import com.example.demo.dto.shouldibuy.VoteRequest;
import com.example.demo.entity.group.GroupMember;
import com.example.demo.entity.group.GroupRoom;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.Provider;
import com.example.demo.entity.shouldibuy.ShouldIBuyType;
import com.example.demo.exception.group.GroupErrorCode;
import com.example.demo.exception.shouldibuy.ShouldIBuyErrorCode;
import com.example.demo.global.config.JpaAuditingConfig;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.exception.CommonErrorCode;
import com.example.demo.global.exception.ErrorCode;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.repository.shouldibuy.ShouldIBuyVoteRepository;
import com.example.demo.service.group.ChatMessageRecorder;
import com.example.demo.service.group.event.ShouldIBuyUpdatedEvent;
import com.example.demo.service.group.GroupMemberValidator;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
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
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 실제 DB(H2)에서 살까말까 작성 · 조회 · 투표 · 결정을 검증한다.
 * 동시 투표 / 투표와 결정 경합은 실제 커밋과 잠금 순서가 중요하므로 테스트 트랜잭션 없이 실행하고 직접 정리한다.
 */
@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({ShouldIBuyService.class, ShouldIBuyAssembler.class, ShouldIBuyAccessValidator.class, com.example.demo.service.report.ReportVisibility.class,
        GroupMemberValidator.class, ChatMessageRecorder.class, JpaAuditingConfig.class,
        ShouldIBuyServiceJpaTest.ClockConfig.class})
@RecordApplicationEvents
class ShouldIBuyServiceJpaTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    /** 2026-12-18 12:00 (KST) */
    private static final Instant START = Instant.parse("2026-12-18T03:00:00Z");
    private static final LocalDateTime NOW = LocalDateTime.ofInstant(START, SEOUL);
    private static final AtomicInteger INVITE_SEQ = new AtomicInteger(1000);

    /** 테스트에서 시간을 앞으로 돌릴 수 있는 Clock */
    static class MutableClock extends Clock {
        private volatile Instant instant = START;

        void set(Instant instant) {
            this.instant = instant;
        }

        void advance(Duration duration) {
            this.instant = instant.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return SEOUL;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }

    @TestConfiguration
    static class ClockConfig {
        @Bean
        MutableClock clock() {
            return new MutableClock();
        }
    }

    @Autowired
    private ShouldIBuyService service;
    @Autowired
    private MemberRepository memberRepository;
    @Autowired
    private ShouldIBuyVoteRepository voteRepository;
    @Autowired
    private MutableClock clock;
    @Autowired
    private EntityManager em;
    @Autowired
    private EntityManagerFactory entityManagerFactory;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @Autowired
    private ApplicationEvents applicationEvents;

    private TransactionTemplate tx;
    private Long authorId;
    private Long friendId;
    private Long strangerId;
    private Long groupA;
    private Long groupB;

    @BeforeEach
    void setUp() {
        clock.set(START);
        tx = new TransactionTemplate(transactionManager);
        authorId = newMember("author");
        friendId = newMember("friend");
        strangerId = newMember("stranger");
        groupA = newGroup("A", authorId, friendId);
        groupB = newGroup("B", authorId, friendId);
    }

    @AfterEach
    void tearDown() {
        // soft delete 된 행까지 지우기 위해 SQL 로 정리
        for (String table : List.of("should_i_buy_vote", "should_i_buy_comment_image", "should_i_buy_comment",
                "should_i_buy_share", "chat_message", "should_i_buy_product_image")) {
            jdbcTemplate.update("delete from " + table);
        }
        jdbcTemplate.update("update should_i_buy_post set purchased_product_id = null");
        for (String table : List.of("should_i_buy_product", "should_i_buy_post", "group_member", "group_room",
                "member")) {
            jdbcTemplate.update("delete from " + table);
        }
    }

    // ---- 작성 / 조회 ----

    @Test
    void 작성하면_상품과_공유_그룹이_저장되고_그룹마다_채팅_카드가_올라간다() {
        ShouldIBuyDetailResponse created = service.create(authorId, new ShouldIBuyCreateRequest(
                ShouldIBuyType.CHOICE, "뭐 살까", "고민", List.of(
                        product("A 화이트", 1000, List.of("https://img/a1", "https://img/a2")),
                        product("B 블랙", 2000, List.of())),
                List.of(groupA, groupB, groupA), ShouldIBuyDuration.H24));

        ShouldIBuySummaryResponse post = created.shouldIBuy();
        assertThat(post.isMine()).isTrue();
        assertThat(post.status()).isEqualTo(ShouldIBuyState.OPEN);
        assertThat(post.closesAt()).isEqualTo(NOW.plusHours(24));
        assertThat(post.products()).extracting(ShouldIBuyProductResponse::name).containsExactly("A 화이트", "B 블랙");
        assertThat(post.products().get(0).imageUrls()).containsExactly("https://img/a1", "https://img/a2");
        assertThat(created.sharedGroups()).extracting(ShouldIBuyGroupResponse::groupId).containsExactly(groupA, groupB);
        assertThat(shouldIBuyCardCount(groupA)).isEqualTo(1);
        assertThat(shouldIBuyCardCount(groupB)).isEqualTo(1);
    }

    @Test
    void 내_그룹이_아니면_403_상품_개수가_틀리면_400() {
        Long strangerGroup = newGroup("S", strangerId);

        assertError(() -> service.create(authorId, buyOrNotRequest(List.of(groupA, strangerGroup))),
                ShouldIBuyErrorCode.NOT_MY_GROUP);
        assertError(() -> service.create(authorId, new ShouldIBuyCreateRequest(ShouldIBuyType.CHOICE, "제목", null,
                        List.of(product("A", 1000, List.of())), List.of(groupA), ShouldIBuyDuration.H6)),
                ShouldIBuyErrorCode.INVALID_PRODUCT_COUNT);
    }

    @Test
    void 그룹_탭은_여러_그룹에_올라온_글을_한_번만_보여준다() {
        Long postId = createBuyOrNot(List.of(groupA, groupB));

        ShouldIBuyListResponse friendView = service.getList(friendId);
        assertThat(friendView.groupItems()).extracting(ShouldIBuySummaryResponse::id).containsExactly(postId);
        assertThat(friendView.groupCount()).isEqualTo(1);
        assertThat(friendView.mineCount()).isZero();

        ShouldIBuyListResponse authorView = service.getList(authorId);
        assertThat(authorView.mineItems()).extracting(ShouldIBuySummaryResponse::id).containsExactly(postId);
        assertThat(authorView.groupCount()).isZero();
        assertThat(authorView.mineCount()).isEqualTo(1);
        assertThat(service.getList(authorId).groupItems()).isEmpty();
        assertThat(service.getList(strangerId).groupItems()).isEmpty();
    }

    @Test
    void 상세의_공유_그룹은_작성자와_내가_함께_속한_그룹만() {
        Long groupC = newGroup("C", authorId);
        Long postId = createBuyOrNot(List.of(groupA, groupB, groupC));
        leave(groupB, friendId);

        assertThat(service.getDetail(postId, friendId).sharedGroups())
                .extracting(ShouldIBuyGroupResponse::groupId).containsExactly(groupA);
        assertThat(service.getDetail(postId, authorId).sharedGroups())
                .extracting(ShouldIBuyGroupResponse::groupId).containsExactly(groupA, groupB, groupC);
    }

    @Test
    void 공유된_그룹의_현재_멤버가_아니면_403() {
        Long postId = createBuyOrNot(List.of(groupA));

        assertError(() -> service.getDetail(postId, strangerId), ShouldIBuyErrorCode.SHOULD_I_BUY_ACCESS_DENIED);
        assertError(() -> service.vote(postId, strangerId, buy()), ShouldIBuyErrorCode.SHOULD_I_BUY_ACCESS_DENIED);
        assertError(() -> service.delete(postId, strangerId), ShouldIBuyErrorCode.SHOULD_I_BUY_ACCESS_DENIED);
        assertError(() -> service.getGroupList(groupA, strangerId, GroupShouldIBuyFilter.ALL),
                GroupErrorCode.NOT_GROUP_MEMBER);

        leave(groupA, friendId);
        assertError(() -> service.getDetail(postId, friendId), ShouldIBuyErrorCode.SHOULD_I_BUY_ACCESS_DENIED);
        assertError(() -> service.vote(postId, friendId, buy()), ShouldIBuyErrorCode.SHOULD_I_BUY_ACCESS_DENIED);
    }

    // ---- 투표 ----

    @Test
    void 투표_재투표_취소에_따라_투표_수가_바뀐다() {
        Long postId = createBuyOrNot(List.of(groupA));

        assertCounts(service.vote(postId, friendId, buy()), 1, 1, 0);
        assertCounts(service.vote(postId, friendId, buy()), 1, 1, 0);
        ShouldIBuyDetailResponse changed = service.vote(postId, friendId, new VoteRequest(VoteChoice.NOT_BUY, null));
        assertCounts(changed, 1, 0, 1);
        assertThat(changed.shouldIBuy().myChoice().type()).isEqualTo(VoteChoice.NOT_BUY);
        ShouldIBuyDetailResponse canceled = service.cancelVote(postId, friendId);
        assertCounts(canceled, 0, 0, 0);
        assertThat(canceled.shouldIBuy().myChoice()).isNull();
        assertCounts(service.cancelVote(postId, friendId), 0, 0, 0);
    }

    @Test
    void 뭐살까는_상품별_투표_수가_바뀐다() {
        ShouldIBuyDetailResponse created = createChoice(List.of(groupA));
        Long postId = created.shouldIBuy().id();
        Long a = created.shouldIBuy().products().get(0).id();
        Long b = created.shouldIBuy().products().get(1).id();

        service.vote(postId, friendId, new VoteRequest(VoteChoice.PRODUCT, a));
        ShouldIBuyDetailResponse changed = service.vote(postId, friendId, new VoteRequest(VoteChoice.PRODUCT, b));

        assertThat(changed.shouldIBuy().voteCount()).isEqualTo(1);
        assertThat(changed.shouldIBuy().products()).extracting(ShouldIBuyProductResponse::voteCount)
                .containsExactly(0, 1);
        assertThat(changed.shouldIBuy().myChoice().productId()).isEqualTo(b);
        assertError(() -> service.vote(postId, friendId, buy()), ShouldIBuyErrorCode.VOTE_TYPE_MISMATCH);
        Long otherProduct = createChoice(List.of(groupA)).shouldIBuy().products().get(0).id();
        assertError(() -> service.vote(postId, friendId, new VoteRequest(VoteChoice.PRODUCT, otherProduct)),
                ShouldIBuyErrorCode.INVALID_PRODUCT);
    }

    @Test
    void 작성자는_투표할_수_없고_유형에_맞지_않는_투표는_400() {
        Long postId = createBuyOrNot(List.of(groupA));

        assertError(() -> service.vote(postId, authorId, buy()), ShouldIBuyErrorCode.AUTHOR_CANNOT_VOTE);
        assertError(() -> service.vote(postId, friendId, new VoteRequest(VoteChoice.PRODUCT, 1L)),
                ShouldIBuyErrorCode.VOTE_TYPE_MISMATCH);
    }

    @Test
    void 동시에_투표해도_투표_수가_맞다() throws Exception {
        List<Long> voters = newMembers("voter", 8);
        Long group = newGroup("V", authorId, voters.toArray(Long[]::new));
        Long postId = createBuyOrNot(List.of(group));

        List<Throwable> failures = runConcurrently(voters.size(), i -> service.vote(postId, voters.get(i),
                new VoteRequest(i % 2 == 0 ? VoteChoice.BUY : VoteChoice.NOT_BUY, null)));

        assertThat(failures).isEmpty();
        assertCounts(service.getDetail(postId, authorId), 8, 4, 4);
        assertThat(voteRepository.countByShouldIBuyPostId(postId)).isEqualTo(8);
    }

    @Test
    void 같은_회원이_동시에_투표와_재투표를_해도_한_표만_남는다() throws Exception {
        Long postId = createBuyOrNot(List.of(groupA));

        List<Throwable> failures = runConcurrently(6, i -> service.vote(postId, friendId,
                new VoteRequest(i % 2 == 0 ? VoteChoice.BUY : VoteChoice.NOT_BUY, null)));

        assertThat(failures).isEmpty();
        ShouldIBuySummaryResponse post = service.getDetail(postId, authorId).shouldIBuy();
        assertThat(post.voteCount()).isEqualTo(1);
        assertThat(post.buyCount() + post.notBuyCount()).isEqualTo(1);
        assertThat(voteRepository.countByShouldIBuyPostId(postId)).isEqualTo(1);
    }

    @Test
    void 투표와_결정이_동시에_들어와도_마감_뒤_투표는_반영되지_않는다() throws Exception {
        List<Long> voters = newMembers("racer", 5);
        Long group = newGroup("R", authorId, voters.toArray(Long[]::new));

        for (int round = 0; round < 5; round++) {
            Long postId = createBuyOrNot(List.of(group));
            List<Throwable> failures = runConcurrently(voters.size() + 1, i -> {
                if (i == voters.size()) {
                    service.decide(postId, authorId, new DecisionRequest(DecisionOutcome.NOT_BOUGHT, null, null));
                } else {
                    service.vote(postId, voters.get(i), buy());
                }
            });

            ShouldIBuySummaryResponse post = service.getDetail(postId, authorId).shouldIBuy();
            assertThat(post.status()).isEqualTo(ShouldIBuyState.DECIDED);
            assertThat(failures).allSatisfy(failure -> assertErrorCode(failure, ShouldIBuyErrorCode.VOTE_CLOSED));
            long votes = voteRepository.countByShouldIBuyPostId(postId);
            assertThat(votes).isEqualTo(voters.size() - failures.size());
            assertThat(post.voteCount()).isEqualTo((int) votes);
            assertThat(post.buyCount()).isEqualTo((int) votes);
        }
    }

    @Test
    void 마감_시간이_지나면_투표와_취소는_409이고_결정_대기에_나온다() {
        Long postId = createBuyOrNot(List.of(groupA), ShouldIBuyDuration.H6);
        service.vote(postId, friendId, buy());

        clock.advance(Duration.ofHours(6));

        assertError(() -> service.vote(postId, friendId, new VoteRequest(VoteChoice.NOT_BUY, null)),
                ShouldIBuyErrorCode.VOTE_CLOSED);
        assertError(() -> service.cancelVote(postId, friendId), ShouldIBuyErrorCode.VOTE_CLOSED);
        assertThat(service.getDetail(postId, friendId).shouldIBuy().status()).isEqualTo(ShouldIBuyState.DECIDING);
        assertThat(service.getPendingDecisions(authorId)).extracting(ShouldIBuySummaryResponse::id)
                .containsExactly(postId);
        assertThat(service.getList(friendId).groupItems()).isEmpty();
        assertThat(service.getList(authorId).mineCount()).isZero();
    }

    // ---- 홈 결과 배너 ----

    @Test
    void 결과_배너는_투표가_마감되고_결정하지_않은_내_글만_최근_마감순() {
        Long first = createBuyOrNot(List.of(groupA), ShouldIBuyDuration.H6);          // NOW+6h 마감
        clock.advance(Duration.ofHours(1));
        Long second = createChoice(List.of(groupA)).shouldIBuy().id();                // NOW+1h+24h 마감
        Long third = createBuyOrNot(List.of(groupA), ShouldIBuyDuration.H12);         // NOW+1h+12h 마감
        Long voting = createBuyOrNot(List.of(groupA), ShouldIBuyDuration.THREE_DAYS);
        service.create(friendId, new ShouldIBuyCreateRequest(ShouldIBuyType.BUY_OR_NOT, "남의 글", null,
                List.of(product(null, 1000, List.of())), List.of(groupA), ShouldIBuyDuration.H6));

        assertThat(service.getResultBanners(authorId)).isEmpty();

        clock.advance(Duration.ofHours(24));   // NOW+25h: first · second · third 마감, voting 진행 중
        List<ShouldIBuyResultBannerResponse> banners = service.getResultBanners(authorId);

        assertThat(banners).extracting(ShouldIBuyResultBannerResponse::shouldIBuyId)
                .containsExactly(second, third, first)
                .doesNotContain(voting);
        assertThat(banners.get(0).type()).isEqualTo(ShouldIBuyType.CHOICE);
        assertThat(banners.get(0).title()).isEqualTo("뭐 살까");
        assertThat(banners.get(0).closedAt()).isEqualTo(NOW.plusHours(25));
        assertThat(banners.get(2).type()).isEqualTo(ShouldIBuyType.BUY_OR_NOT);
        assertThat(banners.get(2).closedAt()).isEqualTo(NOW.plusHours(6));
        assertThat(service.getResultBanners(friendId)).hasSize(1);
    }

    @Test
    void 결과_배너는_결정하거나_삭제하면_바로_빠진다() {
        Long decided = createBuyOrNot(List.of(groupA), ShouldIBuyDuration.H6);
        Long deleted = createBuyOrNot(List.of(groupA), ShouldIBuyDuration.H6);
        Long remaining = createBuyOrNot(List.of(groupA), ShouldIBuyDuration.H6);
        clock.advance(Duration.ofHours(6));
        assertThat(service.getResultBanners(authorId)).hasSize(3);

        service.decide(decided, authorId, new DecisionRequest(DecisionOutcome.NOT_BOUGHT, null, null));
        service.delete(deleted, authorId);

        assertThat(service.getResultBanners(authorId)).extracting(ShouldIBuyResultBannerResponse::shouldIBuyId)
                .containsExactly(remaining);
    }

    @Test
    void 결과_배너는_최대_4개() {
        List<Long> ids = new java.util.ArrayList<>();
        for (int i = 0; i < 5; i++) {
            ids.add(createBuyOrNot(List.of(groupA), ShouldIBuyDuration.H6));
            clock.advance(Duration.ofMinutes(10));
        }
        clock.advance(Duration.ofHours(6));

        assertThat(service.getResultBanners(authorId)).extracting(ShouldIBuyResultBannerResponse::shouldIBuyId)
                .containsExactly(ids.get(4), ids.get(3), ids.get(2), ids.get(1));
    }

    // ---- 결정 ----

    @Test
    void 결정하면_바로_마감되고_다시_결정하면_409() {
        Long postId = createBuyOrNot(List.of(groupA));

        ShouldIBuyDetailResponse decided = service.decide(postId, authorId,
                new DecisionRequest(DecisionOutcome.BOUGHT, null, "고마워"));

        ShouldIBuySummaryResponse post = decided.shouldIBuy();
        assertThat(post.status()).isEqualTo(ShouldIBuyState.DECIDED);
        assertThat(post.decision()).isEqualTo(DecisionOutcome.BOUGHT);
        assertThat(post.purchasedProductId()).isEqualTo(post.products().get(0).id());
        assertThat(post.closingMessage()).isEqualTo("고마워");
        assertThat(jdbcTemplate.queryForObject("select closed_at from should_i_buy_post where id = ?",
                LocalDateTime.class, postId)).isEqualTo(NOW);
        assertError(() -> service.decide(postId, authorId,
                new DecisionRequest(DecisionOutcome.NOT_BOUGHT, null, null)), ShouldIBuyErrorCode.ALREADY_DECIDED);
        assertError(() -> service.vote(postId, friendId, buy()), ShouldIBuyErrorCode.VOTE_CLOSED);
        assertThat(service.getPendingDecisions(authorId)).isEmpty();
    }

    @Test
    void 결정_입력_검사() {
        ShouldIBuyDetailResponse choice = createChoice(List.of(groupA));
        Long choiceId = choice.shouldIBuy().id();
        Long choiceProductA = choice.shouldIBuy().products().get(0).id();
        Long choiceProductB = choice.shouldIBuy().products().get(1).id();
        Long buyOrNotId = createBuyOrNot(List.of(groupA));

        assertError(() -> service.decide(choiceId, friendId,
                new DecisionRequest(DecisionOutcome.NOT_BOUGHT, null, null)), ShouldIBuyErrorCode.NOT_AUTHOR);
        assertError(() -> service.decide(choiceId, authorId,
                new DecisionRequest(DecisionOutcome.BOUGHT, null, null)), CommonErrorCode.INVALID_INPUT_VALUE);
        assertError(() -> service.decide(buyOrNotId, authorId,
                new DecisionRequest(DecisionOutcome.NOT_BOUGHT, choiceProductA, null)),
                CommonErrorCode.INVALID_INPUT_VALUE);
        assertError(() -> service.decide(buyOrNotId, authorId,
                new DecisionRequest(DecisionOutcome.BOUGHT, choiceProductA, null)), ShouldIBuyErrorCode.INVALID_PRODUCT);

        assertThat(service.decide(choiceId, authorId, new DecisionRequest(DecisionOutcome.BOUGHT, choiceProductB, null))
                .shouldIBuy().purchasedProductId()).isEqualTo(choiceProductB);
    }

    // ---- 수정 / 삭제 ----

    @Test
    void 투표가_있으면_제목_내용_링크만_바꿀_수_있다() {
        ShouldIBuyDetailResponse created = createChoice(List.of(groupA, groupB));
        Long postId = created.shouldIBuy().id();
        List<ShouldIBuyProductResponse> products = created.shouldIBuy().products();
        service.vote(postId, friendId, new VoteRequest(VoteChoice.PRODUCT, products.get(0).id()));
        List<Long> groups = List.of(groupA, groupB);

        assertError(() -> service.update(postId, authorId, updateRequest(products, groups,
                p -> new ShouldIBuyProductUpdateRequest(p.id(), p.name(), p.price() + 1, p.linkUrl(), p.imageUrls()))),
                ShouldIBuyErrorCode.LOCKED_AFTER_VOTE);
        assertError(() -> service.update(postId, authorId, updateRequest(products, groups,
                p -> new ShouldIBuyProductUpdateRequest(p.id(), "새 이름", p.price(), p.linkUrl(), p.imageUrls()))),
                ShouldIBuyErrorCode.LOCKED_AFTER_VOTE);
        assertError(() -> service.update(postId, authorId, updateRequest(products, groups,
                p -> new ShouldIBuyProductUpdateRequest(p.id(), p.name(), p.price(), p.linkUrl(), List.of()))),
                ShouldIBuyErrorCode.LOCKED_AFTER_VOTE);
        assertError(() -> service.update(postId, authorId, updateRequest(products, List.of(groupA),
                ShouldIBuyServiceJpaTest::same)), ShouldIBuyErrorCode.LOCKED_AFTER_VOTE);

        ShouldIBuyDetailResponse updated = service.update(postId, authorId, new ShouldIBuyUpdateRequest(
                "새 제목", null, List.of(
                        new ShouldIBuyProductUpdateRequest(products.get(0).id(), products.get(0).name(),
                                products.get(0).price(), "https://new-link", products.get(0).imageUrls()),
                        same(products.get(1))),
                List.of(groupB, groupA)));

        assertThat(updated.shouldIBuy().title()).isEqualTo("새 제목");
        assertThat(updated.shouldIBuy().content()).isNull();
        assertThat(updated.shouldIBuy().products().get(0).linkUrl()).isEqualTo("https://new-link");
        assertThat(updated.shouldIBuy().voteCount()).isEqualTo(1);
    }

    @Test
    void 투표_전에는_상품과_공개_그룹도_바꿀_수_있다() {
        Long groupC = newGroup("C", authorId, strangerId);
        ShouldIBuyDetailResponse created = createChoice(List.of(groupA, groupB));
        Long postId = created.shouldIBuy().id();
        List<ShouldIBuyProductResponse> products = created.shouldIBuy().products();

        ShouldIBuyDetailResponse updated = service.update(postId, authorId, updateRequest(products,
                List.of(groupA, groupC),
                p -> new ShouldIBuyProductUpdateRequest(p.id(), null, 5000, null, List.of("https://img/new"))));

        ShouldIBuyProductResponse first = updated.shouldIBuy().products().get(0);
        assertThat(first.name()).isNull();
        assertThat(first.price()).isEqualTo(5000);
        assertThat(first.imageUrls()).containsExactly("https://img/new");
        assertThat(updated.sharedGroups()).extracting(ShouldIBuyGroupResponse::groupId).containsExactly(groupA, groupC);
        assertThat(shouldIBuyCardCount(groupC)).isEqualTo(1);
        assertThat(service.getDetail(postId, strangerId).sharedGroups())
                .extracting(ShouldIBuyGroupResponse::groupId).containsExactly(groupC);
        assertThat(service.getGroupList(groupB, friendId, GroupShouldIBuyFilter.ALL)).isEmpty();
    }

    // ---- 실시간 SHOULD_I_BUY_UPDATED ----

    @Test
    void 투표_취소_결정_삭제는_공유된_그룹마다_업데이트_이벤트를_낸다() {
        Long postId = createBuyOrNot(List.of(groupA, groupB));
        applicationEvents.clear();

        service.vote(postId, friendId, buy());
        service.vote(postId, friendId, buy()); // 같은 값으로 다시 투표하면 바뀐 게 없어서 이벤트 없음
        service.cancelVote(postId, friendId);
        service.cancelVote(postId, friendId); // 투표가 없으면 이벤트 없음
        service.decide(postId, authorId, new DecisionRequest(DecisionOutcome.NOT_BOUGHT, null, null));
        service.delete(postId, authorId);

        assertThat(updatedEvents()).hasSize(4)
                .allSatisfy(event -> {
                    assertThat(event.shouldIBuyId()).isEqualTo(postId);
                    assertThat(event.groupIds()).containsExactlyInAnyOrder(groupA, groupB);
                });
    }

    @Test
    void 수정으로_공개_그룹이_빠지면_빠진_그룹에도_업데이트_이벤트를_낸다() {
        Long groupC = newGroup("C", authorId, strangerId);
        ShouldIBuyDetailResponse created = createChoice(List.of(groupA, groupB));
        Long postId = created.shouldIBuy().id();
        applicationEvents.clear();

        service.update(postId, authorId, updateRequest(created.shouldIBuy().products(), List.of(groupA, groupC),
                ShouldIBuyServiceJpaTest::same));

        assertThat(updatedEvents()).singleElement().satisfies(event -> {
            assertThat(event.shouldIBuyId()).isEqualTo(postId);
            assertThat(event.groupIds()).containsExactlyInAnyOrder(groupA, groupB, groupC);
        });
    }

    @Test
    void 실패한_변경은_업데이트_이벤트를_내지_않는다() {
        Long postId = createBuyOrNot(List.of(groupA));
        applicationEvents.clear();

        assertError(() -> service.vote(postId, strangerId, buy()), ShouldIBuyErrorCode.SHOULD_I_BUY_ACCESS_DENIED);
        assertError(() -> service.delete(postId, friendId), ShouldIBuyErrorCode.NOT_AUTHOR);

        assertThat(updatedEvents()).isEmpty();
    }

    private List<ShouldIBuyUpdatedEvent> updatedEvents() {
        return applicationEvents.stream(ShouldIBuyUpdatedEvent.class).toList();
    }

    @Test
    void 결정한_글과_남의_글은_수정할_수_없다() {
        ShouldIBuyDetailResponse created = createChoice(List.of(groupA));
        Long postId = created.shouldIBuy().id();
        List<ShouldIBuyProductResponse> products = created.shouldIBuy().products();

        assertError(() -> service.update(postId, friendId, updateRequest(products, List.of(groupA),
                ShouldIBuyServiceJpaTest::same)), ShouldIBuyErrorCode.NOT_AUTHOR);
        assertError(() -> service.update(postId, authorId, new ShouldIBuyUpdateRequest("제목", null,
                List.of(same(products.get(0))), List.of(groupA))), ShouldIBuyErrorCode.INVALID_PRODUCT);

        service.decide(postId, authorId, new DecisionRequest(DecisionOutcome.NOT_BOUGHT, null, null));
        assertError(() -> service.update(postId, authorId, updateRequest(products, List.of(groupA),
                ShouldIBuyServiceJpaTest::same)), ShouldIBuyErrorCode.ALREADY_DECIDED);
    }

    @Test
    void 삭제하면_모든_방에서_사라진다() {
        Long postId = createBuyOrNot(List.of(groupA, groupB));

        assertError(() -> service.delete(postId, friendId), ShouldIBuyErrorCode.NOT_AUTHOR);
        service.delete(postId, authorId);

        assertError(() -> service.getDetail(postId, authorId), ShouldIBuyErrorCode.SHOULD_I_BUY_NOT_FOUND);
        assertError(() -> service.vote(postId, friendId, buy()), ShouldIBuyErrorCode.SHOULD_I_BUY_NOT_FOUND);
        assertThat(service.getList(friendId).groupItems()).isEmpty();
        assertThat(service.getGroupList(groupA, friendId, GroupShouldIBuyFilter.ALL)).isEmpty();
        assertThat(service.getGroupList(groupB, friendId, GroupShouldIBuyFilter.ALL)).isEmpty();
        assertThat(jdbcTemplate.queryForObject("select deleted_at from should_i_buy_post where id = ?",
                LocalDateTime.class, postId)).isEqualTo(NOW);
    }

    // ---- 그룹 목록 / N+1 ----

    @Test
    void 그룹_필터() {
        Long open = createBuyOrNot(List.of(groupA));
        Long bought = createBuyOrNot(List.of(groupA));
        Long notBought = createBuyOrNot(List.of(groupA));
        Long deciding = createBuyOrNot(List.of(groupA), ShouldIBuyDuration.H6);
        service.decide(bought, authorId, new DecisionRequest(DecisionOutcome.BOUGHT, null, null));
        service.decide(notBought, authorId, new DecisionRequest(DecisionOutcome.NOT_BOUGHT, null, null));
        clock.advance(Duration.ofHours(7));

        assertThat(ids(GroupShouldIBuyFilter.ALL)).containsExactly(deciding, notBought, bought, open);
        assertThat(ids(GroupShouldIBuyFilter.OPEN)).containsExactly(open);
        assertThat(ids(GroupShouldIBuyFilter.CLOSED)).containsExactly(deciding, notBought, bought);
        assertThat(ids(GroupShouldIBuyFilter.BOUGHT)).containsExactly(bought);
        assertThat(ids(GroupShouldIBuyFilter.NOT_BOUGHT)).containsExactly(notBought);
    }

    @Test
    void 목록_쿼리_수는_글_수와_상관없다() {
        createChoice(List.of(groupA));
        long one = countQueries(() -> service.getList(friendId));
        long oneInGroup = countQueries(() -> service.getGroupList(groupA, friendId, GroupShouldIBuyFilter.ALL));

        for (int i = 0; i < 4; i++) {
            ShouldIBuyDetailResponse created = createChoice(List.of(groupA, groupB));
            service.vote(created.shouldIBuy().id(), friendId,
                    new VoteRequest(VoteChoice.PRODUCT, created.shouldIBuy().products().get(0).id()));
        }
        long five = countQueries(() -> service.getList(friendId));
        long fiveInGroup = countQueries(() -> service.getGroupList(groupA, friendId, GroupShouldIBuyFilter.ALL));

        assertThat(service.getList(friendId).groupItems()).hasSize(5);
        assertThat(five).isEqualTo(one);
        assertThat(fiveInGroup).isEqualTo(oneInGroup);
    }

    // ---- helpers ----

    private Long newMember(String providerId) {
        return memberRepository.save(Member.create(Provider.KAKAO, providerId, providerId, null)).getId();
    }

    private List<Long> newMembers(String prefix, int count) {
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            ids.add(newMember(prefix + "-" + i));
        }
        return ids;
    }

    private Long newGroup(String name, Long owner, Long... others) {
        return tx.execute(status -> {
            GroupRoom group = GroupRoom.create(name, null, "TEST" + INVITE_SEQ.incrementAndGet());
            em.persist(group);
            em.persist(GroupMember.create(group, em.find(Member.class, owner)));
            for (Long other : others) {
                em.persist(GroupMember.create(group, em.find(Member.class, other)));
            }
            return group.getId();
        });
    }

    private void leave(Long groupId, Long memberId) {
        jdbcTemplate.update("delete from group_member where group_id = ? and member_id = ?", groupId, memberId);
    }

    private long shouldIBuyCardCount(Long groupId) {
        return jdbcTemplate.queryForObject(
                "select count(*) from chat_message where group_id = ? and type = 'SHOULD_I_BUY'", Long.class, groupId);
    }

    private static ShouldIBuyProductRequest product(String name, int price, List<String> imageUrls) {
        return new ShouldIBuyProductRequest(name, price, null, imageUrls);
    }

    private static ShouldIBuyCreateRequest buyOrNotRequest(List<Long> groupIds) {
        return new ShouldIBuyCreateRequest(ShouldIBuyType.BUY_OR_NOT, "에어팟 살까", null,
                List.of(product(null, 359000, List.of())), groupIds, ShouldIBuyDuration.H24);
    }

    private Long createBuyOrNot(List<Long> groupIds) {
        return createBuyOrNot(groupIds, ShouldIBuyDuration.H24);
    }

    private Long createBuyOrNot(List<Long> groupIds, ShouldIBuyDuration duration) {
        return service.create(authorId, new ShouldIBuyCreateRequest(ShouldIBuyType.BUY_OR_NOT, "에어팟 살까", null,
                List.of(product(null, 359000, List.of())), groupIds, duration)).shouldIBuy().id();
    }

    private ShouldIBuyDetailResponse createChoice(List<Long> groupIds) {
        return service.create(authorId, new ShouldIBuyCreateRequest(ShouldIBuyType.CHOICE, "뭐 살까", "고민",
                List.of(product("A", 1000, List.of("https://img/a")), product("B", 2000, List.of())),
                groupIds, ShouldIBuyDuration.H24));
    }

    private static VoteRequest buy() {
        return new VoteRequest(VoteChoice.BUY, null);
    }

    private static ShouldIBuyProductUpdateRequest same(ShouldIBuyProductResponse product) {
        return new ShouldIBuyProductUpdateRequest(product.id(), product.name(), product.price(), product.linkUrl(),
                product.imageUrls());
    }

    /** 첫 번째 상품만 change 로 바꾸고 나머지는 그대로 둔 수정 요청 */
    private static ShouldIBuyUpdateRequest updateRequest(
            List<ShouldIBuyProductResponse> products, List<Long> groupIds,
            Function<ShouldIBuyProductResponse, ShouldIBuyProductUpdateRequest> change) {
        List<ShouldIBuyProductUpdateRequest> items = new ArrayList<>();
        for (int i = 0; i < products.size(); i++) {
            items.add(i == 0 ? change.apply(products.get(i)) : same(products.get(i)));
        }
        return new ShouldIBuyUpdateRequest("뭐 살까", "고민", items, groupIds);
    }

    private List<Long> ids(GroupShouldIBuyFilter filter) {
        return service.getGroupList(groupA, friendId, filter).stream().map(ShouldIBuySummaryResponse::id).toList();
    }

    private static void assertCounts(ShouldIBuyDetailResponse detail, int total, int buy, int notBuy) {
        assertThat(detail.shouldIBuy().voteCount()).isEqualTo(total);
        assertThat(detail.shouldIBuy().buyCount()).isEqualTo(buy);
        assertThat(detail.shouldIBuy().notBuyCount()).isEqualTo(notBuy);
    }

    private long countQueries(Runnable action) {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        action.run();
        return statistics.getPrepareStatementCount();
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
            futures.add(executor.submit((Callable<Void>) () -> {
                start.await();
                task.run(index);
                return null;
            }));
        }
        start.countDown();
        List<Throwable> failures = new ArrayList<>();
        for (Future<?> future : futures) {
            try {
                future.get(30, TimeUnit.SECONDS);
            } catch (ExecutionException e) {
                failures.add(e.getCause());
            }
        }
        executor.shutdown();
        return failures;
    }

    private static void assertError(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run).satisfies(e -> assertErrorCode(e, expected));
    }

    private static void assertErrorCode(Throwable e, ErrorCode expected) {
        assertThat(e).isInstanceOf(BusinessException.class);
        assertThat(((BusinessException) e).getErrorCode()).isEqualTo(expected);
    }
}
