package com.example.demo.service.shouldibuy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.demo.dto.community.CommunityFeedItemResponse;
import com.example.demo.dto.community.CommunityFeedTab;
import com.example.demo.dto.report.ReportRequest;
import com.example.demo.dto.shouldibuy.CommentCreateRequest;
import com.example.demo.dto.shouldibuy.CommentResponse;
import com.example.demo.dto.shouldibuy.DecisionOutcome;
import com.example.demo.dto.shouldibuy.DecisionRequest;
import com.example.demo.dto.shouldibuy.ShouldIBuyCreateRequest;
import com.example.demo.dto.shouldibuy.ShouldIBuyDetailResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyDuration;
import com.example.demo.dto.shouldibuy.ShouldIBuyHistoryResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyProductRequest;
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
import com.example.demo.entity.report.ReportReason;
import com.example.demo.entity.report.ReportTargetType;
import com.example.demo.entity.shouldibuy.CommentVisibility;
import com.example.demo.entity.shouldibuy.ShouldIBuyType;
import com.example.demo.exception.community.CommunityErrorCode;
import com.example.demo.exception.shouldibuy.ShouldIBuyErrorCode;
import com.example.demo.global.config.JpaAuditingConfig;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.exception.CommonErrorCode;
import com.example.demo.global.exception.ErrorCode;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.service.community.CommunityFeedService;
import com.example.demo.service.group.ChatMessageRecorder;
import com.example.demo.service.group.GroupMemberValidator;
import com.example.demo.service.report.ReportService;
import com.example.demo.service.report.ReportVisibility;
import jakarta.persistence.EntityManager;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 실제 DB(H2)에서 살까말까 커뮤니티 공개를 검증한다.
 * <pre>
 * 그룹 A: author, friend          커뮤니티 사용자: stranger(닉네임 있음), nobody(닉네임 없음)
 * </pre>
 */
@DataJpaTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({ShouldIBuyService.class, ShouldIBuyCommentService.class, ShouldIBuyAssembler.class,
        ShouldIBuyAccessValidator.class, GroupMemberValidator.class, ChatMessageRecorder.class, ReportVisibility.class,
        ReportService.class, JpaAuditingConfig.class, ShouldIBuyServiceJpaTest.ClockConfig.class,
        ShouldIBuyCommunityJpaTest.CommunityConfig.class})
class ShouldIBuyCommunityJpaTest {

    private static final AtomicInteger SEQ = new AtomicInteger(7000);

    /** 커뮤니티 피드 서비스와 그 의존성 (패키지 전용 빈 포함) */
    @TestConfiguration
    @ComponentScan(basePackageClasses = CommunityFeedService.class,
            excludeFilters = @ComponentScan.Filter(TestConfiguration.class))
    static class CommunityConfig {
    }

    @Autowired
    private ShouldIBuyService service;
    @Autowired
    private ShouldIBuyCommentService commentService;
    @Autowired
    private CommunityFeedService feedService;
    @Autowired
    private ReportService reportService;
    @Autowired
    private MemberRepository memberRepository;
    @Autowired
    private ShouldIBuyServiceJpaTest.MutableClock clock;
    @Autowired
    private EntityManager em;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate tx;
    private Long authorId;
    private Long friendId;
    private Long strangerId;
    private Long nobodyId;
    private Long groupA;

    @BeforeEach
    void setUp() {
        clock.set(java.time.Instant.parse("2026-12-27T03:00:00Z"));
        tx = new TransactionTemplate(transactionManager);
        authorId = newMember("author", "작성자커뮤");
        friendId = newMember("friend", "친구커뮤");
        strangerId = newMember("stranger", "낯선사람");
        nobodyId = newMember("nobody", null);
        groupA = newGroup(authorId, friendId);
    }

    @AfterEach
    void tearDown() {
        for (String table : List.of("should_i_buy_vote", "should_i_buy_comment_image", "report", "member_block")) {
            jdbcTemplate.update("delete from " + table);
        }
        jdbcTemplate.update("update should_i_buy_comment set parent_id = null");
        for (String table : List.of("should_i_buy_comment", "should_i_buy_share", "chat_message",
                "should_i_buy_product_image")) {
            jdbcTemplate.update("delete from " + table);
        }
        jdbcTemplate.update("update should_i_buy_post set purchased_product_id = null");
        for (String table : List.of("should_i_buy_product", "should_i_buy_post", "group_member", "group_room",
                "member")) {
            jdbcTemplate.update("delete from " + table);
        }
    }

    // ---- 작성 ----

    @Test
    void 그룹_없이_커뮤니티에만_공개할_수_있고_커뮤니티_피드에_나온다() {
        ShouldIBuyDetailResponse created = create(List.of(), true);

        assertThat(created.shouldIBuy().community()).isTrue();
        assertThat(created.sharedGroups()).isEmpty();
        assertThat(count("should_i_buy_share")).isZero();
        assertThat(count("chat_message")).isZero();
        assertThat(feedShouldIBuyIds(strangerId, CommunityFeedTab.ALL)).containsExactly(created.shouldIBuy().id());
        assertThat(feedShouldIBuyIds(strangerId, CommunityFeedTab.SHOULD_I_BUY))
                .containsExactly(created.shouldIBuy().id());
        assertThat(feedShouldIBuyIds(strangerId, CommunityFeedTab.WHAT_TO_BUY)).isEmpty();
    }

    @Test
    void 그룹과_커뮤니티에_함께_올리면_그룹_채팅에도_카드가_올라간다() {
        ShouldIBuyDetailResponse created = create(List.of(groupA), true);

        assertThat(created.shouldIBuy().community()).isTrue();
        assertThat(created.sharedGroups()).hasSize(1);
        assertThat(count("chat_message")).isEqualTo(1);
        assertThat(feedShouldIBuyIds(strangerId, CommunityFeedTab.ALL)).containsExactly(created.shouldIBuy().id());
    }

    @Test
    void 그룹도_커뮤니티도_없으면_400() {
        assertError(() -> create(List.of(), false), CommonErrorCode.INVALID_INPUT_VALUE);
        assertError(() -> create(null, null), CommonErrorCode.INVALID_INPUT_VALUE);
        assertThat(count("should_i_buy_post")).isZero();
    }

    @Test
    void 커뮤니티에_공개하려면_작성자에게_커뮤니티_닉네임이_필요하다() {
        Long noNickname = newMember("writer", null);
        newGroupWith(noNickname);

        assertError(() -> service.create(noNickname, request(List.of(), true)),
                CommunityErrorCode.COMMUNITY_NICKNAME_REQUIRED);
        assertThat(count("should_i_buy_post")).isZero();
    }

    // ---- 비멤버 접근 ----

    @Test
    void 커뮤니티_공개_글은_비멤버도_보고_투표하고_댓글을_달_수_있다() {
        Long postId = create(List.of(groupA), true).shouldIBuy().id();

        ShouldIBuyDetailResponse seen = service.getDetail(postId, strangerId);
        assertThat(seen.shouldIBuy().author().nickname()).isEqualTo("작성자커뮤");
        assertThat(seen.sharedGroups()).isEmpty();
        assertThat(service.getDetail(postId, friendId).shouldIBuy().author().nickname()).isEqualTo("author");
        assertThat(service.getDetail(postId, friendId).sharedGroups()).hasSize(1);

        ShouldIBuyDetailResponse voted = service.vote(postId, strangerId, new VoteRequest(VoteChoice.BUY, null));
        assertThat(voted.shouldIBuy().voteCount()).isEqualTo(1);
        assertThat(voted.shouldIBuy().myChoice()).isNotNull();
        assertThat(voted.shouldIBuy().author().nickname()).isEqualTo("작성자커뮤");
        service.cancelVote(postId, strangerId);

        CommentResponse comment = commentService.create(postId, strangerId,
                new CommentCreateRequest("커뮤니티에서 왔어요", null, CommentVisibility.ALL, null));
        assertThat(comment.author().nickname()).isEqualTo("낯선사람");
        assertThat(comment.groups()).isEmpty();
    }

    @Test
    void 댓글_작성자는_보는_사람에_따라_커뮤니티_닉네임으로_보인다() {
        Long postId = create(List.of(groupA), true).shouldIBuy().id();
        commentService.create(postId, friendId, new CommentCreateRequest("친구 댓글", null, CommentVisibility.ALL, null));
        commentService.create(postId, strangerId, new CommentCreateRequest("낯선 댓글", null, CommentVisibility.ALL, null));
        commentService.create(postId, authorId, new CommentCreateRequest("작성자 댓글", null, CommentVisibility.ALL, null));

        // 커뮤니티 사용자에게는 모두 커뮤니티 닉네임, 그룹 정보 없음
        List<CommentResponse> seenByStranger = commentService.getComments(postId, strangerId).comments();
        assertThat(seenByStranger).extracting(c -> c.author().nickname())
                .containsExactly("친구커뮤", "낯선사람", "작성자커뮤");
        assertThat(seenByStranger).allMatch(c -> c.groups().isEmpty());

        // 그룹 멤버에게는 그룹 사람은 원래 닉네임, 커뮤니티 사람은 커뮤니티 닉네임
        assertThat(commentService.getComments(postId, friendId).comments()).extracting(c -> c.author().nickname())
                .containsExactly("friend", "낯선사람", "author");
        assertThat(commentService.getComments(postId, authorId).comments()).extracting(c -> c.author().nickname())
                .containsExactly("friend", "낯선사람", "author");
    }

    @Test
    void 멘션은_작성자와_같은_닉네임_규칙이고_커뮤니티로_볼_때_차단한_사람이면_null() {
        Long postId = create(List.of(groupA), true).shouldIBuy().id();
        Long otherId = newMember("other", "다른커뮤");
        Long parentId = commentService.create(postId, strangerId,
                new CommentCreateRequest("낯선 댓글", null, CommentVisibility.ALL, null)).id();
        Long friendReply = commentService.create(postId, friendId,
                new CommentCreateRequest("친구 답글", null, CommentVisibility.ALL, parentId)).id();
        Long otherReply = commentService.create(postId, otherId,
                new CommentCreateRequest("다른 사람 답글", null, CommentVisibility.ALL, parentId)).id();
        CommentResponse toFriend = commentService.create(postId, strangerId,
                new CommentCreateRequest("친구에게", null, CommentVisibility.ALL, friendReply));
        CommentResponse toOther = commentService.create(postId, friendId,
                new CommentCreateRequest("다른 사람에게", null, CommentVisibility.ALL, otherReply));
        assertThat(toFriend.mention().nickname()).isEqualTo("친구커뮤");
        assertThat(toOther.mention().nickname()).isEqualTo("다른커뮤");

        // 그룹 멤버가 보면 그룹 사람은 원래 닉네임, 커뮤니티 사람은 커뮤니티 닉네임
        assertThat(mentions(postId, authorId)).containsExactly(null, null, "friend", "다른커뮤");
        // 커뮤니티 사용자가 보면 모두 커뮤니티 닉네임
        assertThat(mentions(postId, strangerId)).containsExactly(null, null, "친구커뮤", "다른커뮤");

        tx.executeWithoutResult(status -> em.persist(com.example.demo.entity.member.MemberBlock.create(
                em.find(Member.class, strangerId), em.find(Member.class, otherId))));

        // 차단한 사람의 답글은 빠지고, 차단한 사람을 멘션한 답글은 남지만 mention 은 null
        List<CommentResponse> replies = commentService.getComments(postId, strangerId).comments().get(0).replies();
        assertThat(replies).extracting(CommentResponse::id).containsExactly(friendReply, toFriend.id(), toOther.id());
        assertThat(replies.get(2).mention()).isNull();
        // 그룹 멤버로 볼 때는 차단과 상관없다
        assertThat(mentions(postId, authorId)).containsExactly(null, null, "friend", "다른커뮤");
    }

    @Test
    void 멤버만_댓글은_커뮤니티_사용자에게_가려진다() {
        Long postId = create(List.of(groupA), true).shouldIBuy().id();
        commentService.create(postId, friendId, new CommentCreateRequest("멤버만", null,
                CommentVisibility.MEMBERS_ONLY, null));

        assertThat(commentService.getComments(postId, strangerId).comments()).singleElement().satisfies(c -> {
            assertThat(c.isPrivate()).isTrue();
            assertThat(c.content()).isNull();
            assertThat(c.author()).isNull();
        });
        assertThat(commentService.getComments(postId, authorId).comments().get(0).isPrivate()).isFalse();
    }

    @Test
    void 커뮤니티_닉네임이_없으면_보기만_하고_투표_댓글은_409() {
        Long postId = create(List.of(), true).shouldIBuy().id();

        assertThat(service.getDetail(postId, nobodyId).shouldIBuy().id()).isEqualTo(postId);
        assertThat(commentService.getComments(postId, nobodyId).comments()).isEmpty();
        assertError(() -> service.vote(postId, nobodyId, new VoteRequest(VoteChoice.BUY, null)),
                CommunityErrorCode.COMMUNITY_NICKNAME_REQUIRED);
        assertError(() -> commentService.create(postId, nobodyId,
                new CommentCreateRequest("댓글", null, CommentVisibility.ALL, null)),
                CommunityErrorCode.COMMUNITY_NICKNAME_REQUIRED);
        assertThat(count("should_i_buy_vote")).isZero();
    }

    @Test
    void 커뮤니티_미공개_글은_비멤버에게_403() {
        Long postId = create(List.of(groupA), false).shouldIBuy().id();

        assertError(() -> service.getDetail(postId, strangerId), ShouldIBuyErrorCode.SHOULD_I_BUY_ACCESS_DENIED);
        assertError(() -> service.vote(postId, strangerId, new VoteRequest(VoteChoice.BUY, null)),
                ShouldIBuyErrorCode.SHOULD_I_BUY_ACCESS_DENIED);
        assertError(() -> commentService.getComments(postId, strangerId),
                ShouldIBuyErrorCode.SHOULD_I_BUY_ACCESS_DENIED);
        assertError(() -> commentService.create(postId, strangerId,
                new CommentCreateRequest("댓글", null, CommentVisibility.ALL, null)),
                ShouldIBuyErrorCode.SHOULD_I_BUY_ACCESS_DENIED);
        assertThat(feedShouldIBuyIds(strangerId, CommunityFeedTab.ALL)).isEmpty();
    }

    @Test
    void 비멤버는_수정_삭제_결정을_할_수_없다() {
        Long postId = create(List.of(), true).shouldIBuy().id();

        assertError(() -> service.delete(postId, strangerId), ShouldIBuyErrorCode.NOT_AUTHOR);
        assertError(() -> service.decide(postId, strangerId,
                new DecisionRequest(DecisionOutcome.NOT_BOUGHT, null, null)), ShouldIBuyErrorCode.NOT_AUTHOR);
    }

    @Test
    void 결정하면_커뮤니티_사용자도_결과를_본다() {
        Long postId = create(List.of(), true).shouldIBuy().id();
        service.decide(postId, authorId, new DecisionRequest(DecisionOutcome.BOUGHT, null, "샀어요"));

        ShouldIBuySummaryResponse seen = service.getDetail(postId, strangerId).shouldIBuy();
        assertThat(seen.status()).isEqualTo(ShouldIBuyState.DECIDED);
        assertThat(seen.decision()).isEqualTo(DecisionOutcome.BOUGHT);
        assertThat(seen.purchasedProductId()).isNotNull();
        assertThat(seen.closingMessage()).isEqualTo("샀어요");
    }

    // ---- 신고 숨김 ----

    @Test
    void 신고가_5건_쌓이면_비멤버에게는_404이고_멤버와_작성자에게는_보인다() {
        Long postId = create(List.of(groupA), true).shouldIBuy().id();
        for (int i = 0; i < 5; i++) {
            reportService.report(newMember("rp" + SEQ.incrementAndGet(), null),
                    new ReportRequest(ReportTargetType.SHOULD_I_BUY, postId, ReportReason.SPAM));
        }

        assertError(() -> service.getDetail(postId, strangerId), ShouldIBuyErrorCode.SHOULD_I_BUY_NOT_FOUND);
        assertError(() -> service.vote(postId, strangerId, new VoteRequest(VoteChoice.BUY, null)),
                ShouldIBuyErrorCode.SHOULD_I_BUY_NOT_FOUND);
        assertError(() -> commentService.getComments(postId, strangerId), ShouldIBuyErrorCode.SHOULD_I_BUY_NOT_FOUND);
        assertThat(feedShouldIBuyIds(strangerId, CommunityFeedTab.ALL)).isEmpty();

        assertThat(service.getDetail(postId, friendId).shouldIBuy().id()).isEqualTo(postId);
        assertThat(service.getDetail(postId, authorId).shouldIBuy().id()).isEqualTo(postId);
        service.vote(postId, friendId, new VoteRequest(VoteChoice.BUY, null));
    }

    // ---- 수정 ----

    @Test
    void 투표_전에는_커뮤니티_공개를_바꿀_수_있고_투표_후에는_409() {
        ShouldIBuyDetailResponse created = create(List.of(groupA), false);
        Long postId = created.shouldIBuy().id();

        assertThat(service.update(postId, authorId, update(created, List.of(groupA), true)).shouldIBuy().community())
                .isTrue();
        assertThat(service.getDetail(postId, strangerId).shouldIBuy().id()).isEqualTo(postId);

        // 그룹을 모두 빼고 커뮤니티에만
        assertThat(service.update(postId, authorId, update(created, List.of(), true)).sharedGroups()).isEmpty();
        assertError(() -> service.update(postId, authorId, update(created, List.of(), false)),
                CommonErrorCode.INVALID_INPUT_VALUE);

        service.vote(postId, strangerId, new VoteRequest(VoteChoice.BUY, null));
        assertError(() -> service.update(postId, authorId, update(created, List.of(), false)),
                CommonErrorCode.INVALID_INPUT_VALUE);
        assertError(() -> service.update(postId, authorId, update(created, List.of(groupA), false)),
                ShouldIBuyErrorCode.LOCKED_AFTER_VOTE);
        // 같은 값이면 제목은 바꿀 수 있다
        assertThat(service.update(postId, authorId, update(created, List.of(), true)).shouldIBuy().community())
                .isTrue();
    }

    @Test
    void 수정할_때_community를_생략하면_기존_공개_여부를_유지한다() {
        ShouldIBuyDetailResponse created = create(List.of(), true);
        Long postId = created.shouldIBuy().id();

        // 그룹 없이 커뮤니티에만 올린 글도 community 없이 수정할 수 있다
        ShouldIBuyDetailResponse updated = service.update(postId, authorId, update(created, List.of(), null));
        assertThat(updated.shouldIBuy().community()).isTrue();
        assertThat(updated.shouldIBuy().title()).isEqualTo("에어팟 살까 (수정)");
        assertThat(service.getDetail(postId, strangerId).shouldIBuy().id()).isEqualTo(postId);

        // 그룹을 추가해도 커뮤니티 공개는 그대로
        assertThat(service.update(postId, authorId, update(created, List.of(groupA), null)).shouldIBuy().community())
                .isTrue();

        // 비공개 글을 community 없이 그룹을 모두 빼면 400
        ShouldIBuyDetailResponse groupOnly = create(List.of(groupA), false);
        assertError(() -> service.update(groupOnly.shouldIBuy().id(), authorId, update(groupOnly, List.of(), null)),
                CommonErrorCode.INVALID_INPUT_VALUE);
        assertThat(service.update(groupOnly.shouldIBuy().id(), authorId, update(groupOnly, List.of(groupA), null))
                .shouldIBuy().community()).isFalse();
    }

    @Test
    void 투표_후에도_community_없이_제목을_수정할_수_있다() {
        ShouldIBuyDetailResponse created = create(List.of(groupA), true);
        Long postId = created.shouldIBuy().id();
        service.vote(postId, strangerId, new VoteRequest(VoteChoice.BUY, null));

        ShouldIBuyDetailResponse updated = service.update(postId, authorId, update(created, List.of(groupA), null));
        assertThat(updated.shouldIBuy().title()).isEqualTo("에어팟 살까 (수정)");
        assertThat(updated.shouldIBuy().community()).isTrue();
        assertThat(service.getDetail(postId, strangerId).shouldIBuy().id()).isEqualTo(postId);
    }

    @Test
    void 커뮤니티_공개를_끄면_비멤버는_다시_403() {
        ShouldIBuyDetailResponse created = create(List.of(groupA), true);
        Long postId = created.shouldIBuy().id();

        service.update(postId, authorId, update(created, List.of(groupA), false));

        assertError(() -> service.getDetail(postId, strangerId), ShouldIBuyErrorCode.SHOULD_I_BUY_ACCESS_DENIED);
        assertThat(feedShouldIBuyIds(strangerId, CommunityFeedTab.ALL)).isEmpty();
    }

    // ---- 내 기록 ----

    @Test
    void 내_살까말까_기록은_그룹_커뮤니티_공개_모두_최신순_커서() {
        Long groupOnly = create(List.of(groupA), false).shouldIBuy().id();
        clock.advance(Duration.ofMinutes(1));
        Long communityOnly = create(List.of(), true).shouldIBuy().id();
        clock.advance(Duration.ofMinutes(1));
        Long both = create(List.of(groupA), true).shouldIBuy().id();
        Long deleted = create(List.of(groupA), false).shouldIBuy().id();
        service.delete(deleted, authorId);
        service.create(friendId, request(List.of(groupA), false));

        ShouldIBuyHistoryResponse all = service.getMyHistory(authorId, null, 20);
        assertThat(all.items()).extracting(ShouldIBuySummaryResponse::id).containsExactly(both, communityOnly, groupOnly);
        assertThat(all.items()).extracting(ShouldIBuySummaryResponse::community).containsExactly(true, true, false);
        assertThat(all.hasNext()).isFalse();

        ShouldIBuyHistoryResponse page1 = service.getMyHistory(authorId, null, 2);
        assertThat(page1.items()).extracting(ShouldIBuySummaryResponse::id).containsExactly(both, communityOnly);
        assertThat(page1.hasNext()).isTrue();
        ShouldIBuyHistoryResponse page2 = service.getMyHistory(authorId, page1.nextCursor(), 2);
        assertThat(page2.items()).extracting(ShouldIBuySummaryResponse::id).containsExactly(groupOnly);
        assertThat(page2.hasNext()).isFalse();

        assertError(() -> service.getMyHistory(authorId, null, 0), CommonErrorCode.INVALID_INPUT_VALUE);
    }

    // ---- helpers ----

    private ShouldIBuyDetailResponse create(List<Long> groupIds, Boolean community) {
        return service.create(authorId, request(groupIds, community));
    }

    private static ShouldIBuyCreateRequest request(List<Long> groupIds, Boolean community) {
        return new ShouldIBuyCreateRequest(ShouldIBuyType.BUY_OR_NOT, "에어팟 살까", null,
                List.of(new ShouldIBuyProductRequest("에어팟", 359000, null, List.of())), groupIds,
                ShouldIBuyDuration.H24, community);
    }

    private static ShouldIBuyUpdateRequest update(ShouldIBuyDetailResponse created, List<Long> groupIds,
                                                  Boolean community) {
        var product = created.shouldIBuy().products().get(0);
        return new ShouldIBuyUpdateRequest("에어팟 살까 (수정)", null,
                List.of(new ShouldIBuyProductUpdateRequest(product.id(), product.name(), product.price(),
                        product.linkUrl(), product.imageUrls())), groupIds, community);
    }

    /** 첫 최상위 댓글의 답글들의 멘션 닉네임 (없으면 null) */
    private List<String> mentions(Long postId, Long viewerId) {
        return commentService.getComments(postId, viewerId).comments().get(0).replies().stream()
                .map(reply -> reply.mention() == null ? null : reply.mention().nickname())
                .toList();
    }

    private Long newMember(String providerId, String communityNickname) {
        Member member = Member.create(Provider.KAKAO, providerId, providerId, null);
        if (communityNickname != null) {
            member.updateCommunityNickname(communityNickname);
        }
        return memberRepository.save(member).getId();
    }

    private Long newGroup(Long owner, Long... others) {
        return tx.execute(status -> {
            GroupRoom group = GroupRoom.create("A", null, "CMT" + SEQ.incrementAndGet());
            em.persist(group);
            em.persist(GroupMember.create(group, em.find(Member.class, owner)));
            for (Long other : others) {
                em.persist(GroupMember.create(group, em.find(Member.class, other)));
            }
            return group.getId();
        });
    }

    private void newGroupWith(Long owner) {
        newGroup(owner);
    }

    private List<Long> feedShouldIBuyIds(Long viewer, CommunityFeedTab tab) {
        return feedService.getFeed(viewer, tab, null, 20).items().stream()
                .map(CommunityFeedItemResponse::shouldIBuy)
                .filter(java.util.Objects::nonNull)
                .map(item -> item.id())
                .toList();
    }

    private long count(String table) {
        return jdbcTemplate.queryForObject("select count(*) from " + table, Long.class);
    }

    private static void assertError(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run).satisfies(e -> {
            assertThat(e).isInstanceOf(BusinessException.class);
            assertThat(((BusinessException) e).getErrorCode()).isEqualTo(expected);
        });
    }
}
