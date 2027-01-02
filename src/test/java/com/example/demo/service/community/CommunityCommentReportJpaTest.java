package com.example.demo.service.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.demo.dto.community.CommunityCommentCreateRequest;
import com.example.demo.dto.community.CommunityCommentListResponse;
import com.example.demo.dto.community.CommunityCommentResponse;
import com.example.demo.dto.community.CommunityFeedItemResponse;
import com.example.demo.dto.community.CommunityFeedItemType;
import com.example.demo.dto.community.CommunityFeedTab;
import com.example.demo.dto.community.CommunityPostListResponse;
import com.example.demo.dto.community.CommunityPostRequest;
import com.example.demo.dto.community.CommunityPostSummaryResponse;
import com.example.demo.dto.report.ReportRequest;
import com.example.demo.entity.community.CommunityTopic;
import com.example.demo.entity.group.GroupMember;
import com.example.demo.entity.group.GroupRoom;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.Provider;
import com.example.demo.entity.report.ReportReason;
import com.example.demo.entity.report.ReportTargetType;
import com.example.demo.entity.shouldibuy.CommentVisibility;
import com.example.demo.entity.shouldibuy.ShouldIBuyComment;
import com.example.demo.entity.shouldibuy.ShouldIBuyPost;
import com.example.demo.entity.shouldibuy.ShouldIBuyProduct;
import com.example.demo.entity.shouldibuy.ShouldIBuyShare;
import com.example.demo.entity.shouldibuy.ShouldIBuyType;
import com.example.demo.exception.community.CommunityErrorCode;
import com.example.demo.exception.report.ReportErrorCode;
import com.example.demo.global.config.JpaAuditingConfig;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.exception.CommonErrorCode;
import com.example.demo.global.exception.ErrorCode;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.service.member.MemberService;
import com.example.demo.service.report.ReportService;
import com.example.demo.service.report.ReportVisibility;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 실제 DB(H2)에서 커뮤니티 댓글(답글 깊이 · 빈 댓글 · 삭제된 부모 자리표시) · 신고(중복 · 본인 · 볼 수 없는 대상) ·
 * 신고 5건 숨김 · 댓글 단 글을 검증한다.
 */
@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({CommunityCommentService.class, CommunityPostService.class, CommunityFeedService.class,
        CommunityAssembler.class, CommunityPostReader.class, MemberService.class, ReportService.class,
        ReportVisibility.class, JpaAuditingConfig.class, CommunityServiceJpaTest.ClockConfig.class})
class CommunityCommentReportJpaTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final Instant START = Instant.parse("2026-12-27T03:00:00Z");
    private static final AtomicInteger INVITE_SEQ = new AtomicInteger(9000);

    @Autowired
    private CommunityCommentService commentService;
    @Autowired
    private CommunityPostService postService;
    @Autowired
    private CommunityFeedService feedService;
    @Autowired
    private ReportService reportService;
    @Autowired
    private MemberRepository memberRepository;
    @Autowired
    private CommunityServiceJpaTest.MutableClock clock;
    @Autowired
    private EntityManager em;
    @Autowired
    private EntityManagerFactory entityManagerFactory;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate tx;
    private Long authorId;
    private Long viewerId;
    private Long postId;

    @BeforeEach
    void setUp() {
        clock.set(START);
        tx = new TransactionTemplate(transactionManager);
        authorId = newMember("author", "작성자");
        viewerId = newMember("viewer", "구경꾼");
        postId = createPost(authorId, "장보기 후기");
    }

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("delete from community_comment_image");
        jdbcTemplate.update("delete from member_block");
        jdbcTemplate.update("update community_comment set parent_id = null");
        jdbcTemplate.update("update should_i_buy_comment set parent_id = null");
        for (String table : List.of("community_comment", "community_bookmark", "community_post_image",
                "community_post", "report", "should_i_buy_comment", "should_i_buy_share", "should_i_buy_product_image",
                "should_i_buy_product", "should_i_buy_post", "group_member", "group_room", "member")) {
            jdbcTemplate.update("delete from " + table);
        }
    }

    // ---- 댓글 작성 ----

    @Test
    void 댓글과_답글은_오래된_순이고_답글은_부모_아래에() {
        CommunityCommentResponse first = write(viewerId, "첫 댓글", null);
        CommunityCommentResponse authorReply = write(authorId, "작성자 답글", first.id());
        CommunityCommentResponse second = writeWithImages(viewerId, null, List.of("https://img/c1"), null);

        CommunityCommentListResponse list = commentService.getComments(postId, viewerId);

        assertThat(list.commentCount()).isEqualTo(3);
        assertThat(list.comments()).extracting(CommunityCommentResponse::id).containsExactly(first.id(), second.id());
        CommunityCommentResponse top = list.comments().get(0);
        assertThat(top.isMine()).isTrue();
        assertThat(top.isPostAuthor()).isFalse();
        assertThat(top.author().communityNickname()).isEqualTo("구경꾼");
        assertThat(top.replies()).singleElement().satisfies(reply -> {
            assertThat(reply.id()).isEqualTo(authorReply.id());
            assertThat(reply.isPostAuthor()).isTrue();
            assertThat(reply.isMine()).isFalse();
            assertThat(reply.replies()).isEmpty();
        });
        assertThat(list.comments().get(1).content()).isNull();
        assertThat(list.comments().get(1).imageUrls()).containsExactly("https://img/c1");
        assertThat(postService.getDetail(postId, viewerId).commentCount()).isEqualTo(3);
    }

    @Test
    void 답글에_답글을_달면_최상위_댓글_아래에_저장하고_답한_사람을_멘션한다() {
        Long parent = write(viewerId, "댓글", null).id();
        CommunityCommentResponse reply = write(authorId, "답글", parent);
        assertThat(reply.mention()).isNull();

        CommunityCommentResponse created = write(viewerId, "답글의 답글", reply.id());

        assertThat(created.mention().memberId()).isEqualTo(authorId);
        assertThat(created.mention().nickname()).isEqualTo("작성자");
        assertThat(jdbcTemplate.queryForObject("select parent_id from community_comment where id = ?", Long.class,
                created.id())).isEqualTo(parent);
        CommunityCommentResponse top = commentService.getComments(postId, viewerId).comments().get(0);
        assertThat(top.mention()).isNull();
        assertThat(top.replies()).extracting(CommunityCommentResponse::id).containsExactly(reply.id(), created.id());
        assertThat(top.replies().get(0).mention()).isNull();
        assertThat(top.replies().get(1).mention().nickname()).isEqualTo("작성자");
        assertThat(commentService.getComments(postId, viewerId).commentCount()).isEqualTo(3);
    }

    @Test
    void 멘션_대상이_탈퇴하면_탈퇴한_뭉치_차단하면_null() {
        Long third = newMember("third", "셋째");
        Long parent = write(viewerId, "댓글", null).id();
        Long authorReply = write(authorId, "작성자 답글", parent).id();
        Long thirdReply = write(third, "셋째 답글", parent).id();
        write(viewerId, "작성자에게", authorReply);
        write(authorId, "셋째에게", thirdReply);

        commentService.delete(postId, thirdReply, third);
        tx.executeWithoutResult(status -> em.find(Member.class, third).withdraw(START.atZone(SEOUL).toLocalDateTime()));
        List<CommunityCommentResponse> replies = commentService.getComments(postId, viewerId).comments().get(0)
                .replies();
        assertThat(replies).extracting(r -> r.mention() == null ? null : r.mention().nickname())
                .containsExactly(null, "작성자", Member.WITHDRAWN_NICKNAME);

        Long fourth = newMember("fourth", "넷째");
        write(fourth, "구경꾼에게", write(viewerId, "구경꾼 답글", parent).id());
        tx.executeWithoutResult(status -> em.persist(com.example.demo.entity.member.MemberBlock.create(
                em.find(Member.class, authorId), em.find(Member.class, viewerId))));
        List<CommunityCommentResponse> seenByAuthor = commentService.getComments(postId, authorId).comments().get(0)
                .replies();
        // 작성자가 구경꾼을 차단: 구경꾼의 답글은 빠지고, 구경꾼을 멘션한 넷째의 답글은 남지만 mention 은 null
        assertThat(seenByAuthor).extracting(CommunityCommentResponse::content)
                .containsExactly("작성자 답글", "셋째에게", "구경꾼에게");
        assertThat(seenByAuthor.get(2).mention()).isNull();
    }

    @Test
    void 다른_글_삭제된_댓글_부모가_삭제된_답글에_다는_답글은_400() {
        Long parent = write(viewerId, "댓글", null).id();
        Long reply = write(authorId, "답글", parent).id();
        Long otherPost = createPost(authorId, "다른 글");
        Long otherComment = commentService.create(otherPost, viewerId, request("다른 글 댓글", null)).id();

        assertError(() -> write(viewerId, "남의 글 댓글에 답글", otherComment), CommunityErrorCode.INVALID_PARENT_COMMENT);
        assertError(() -> commentService.create(otherPost, viewerId, request("다른 글의 답글", reply)),
                CommunityErrorCode.INVALID_PARENT_COMMENT);
        commentService.delete(postId, parent, viewerId);
        assertError(() -> write(viewerId, "삭제된 댓글에 답글", parent), CommunityErrorCode.INVALID_PARENT_COMMENT);
        assertError(() -> write(viewerId, "부모가 삭제된 답글에 답글", reply), CommunityErrorCode.INVALID_PARENT_COMMENT);
    }

    @Test
    void 내용과_사진이_모두_비면_400() {
        assertError(() -> writeWithImages(viewerId, null, List.of(), null), CommonErrorCode.INVALID_INPUT_VALUE);
        assertError(() -> writeWithImages(viewerId, "   ", null, null), CommonErrorCode.INVALID_INPUT_VALUE);
        assertThat(count("community_comment")).isZero();
    }

    @Test
    void 커뮤니티_닉네임이_없으면_409_없는_글은_404() {
        Long noNickname = newMember("nobody", null);

        assertError(() -> write(noNickname, "댓글", null), CommunityErrorCode.COMMUNITY_NICKNAME_REQUIRED);
        assertError(() -> commentService.create(999_999L, viewerId, request("댓글", null)),
                CommunityErrorCode.POST_NOT_FOUND);
        assertError(() -> commentService.getComments(999_999L, viewerId), CommunityErrorCode.POST_NOT_FOUND);
    }

    // ---- 삭제 ----

    @Test
    void 남의_댓글은_삭제할_수_없다() {
        Long comment = write(viewerId, "댓글", null).id();

        assertError(() -> commentService.delete(postId, comment, authorId), CommunityErrorCode.NOT_COMMENT_WRITER);
        assertError(() -> commentService.delete(createPost(authorId, "다른 글"), comment, viewerId),
                CommunityErrorCode.COMMENT_NOT_FOUND);
        commentService.delete(postId, comment, viewerId);
        assertError(() -> commentService.delete(postId, comment, viewerId), CommunityErrorCode.COMMENT_NOT_FOUND);
    }

    @Test
    void 답글이_있는_댓글을_지우면_삭제된_댓글로_남고_답글이_모두_사라지면_자리표시도_사라진다() {
        Long parent = write(viewerId, "지울 댓글", null).id();
        Long reply = write(authorId, "답글", parent).id();
        Long lonely = write(viewerId, "답글 없는 댓글", null).id();

        commentService.delete(postId, parent, viewerId);
        commentService.delete(postId, lonely, viewerId);

        CommunityCommentListResponse list = commentService.getComments(postId, authorId);
        assertThat(list.comments()).singleElement().satisfies(placeholder -> {
            assertThat(placeholder.id()).isEqualTo(parent);
            assertThat(placeholder.isDeleted()).isTrue();
            assertThat(placeholder.author()).isNull();
            assertThat(placeholder.content()).isNull();
            assertThat(placeholder.createdAt()).isNull();
            assertThat(placeholder.replies()).extracting(CommunityCommentResponse::id).containsExactly(reply);
        });
        assertThat(list.commentCount()).isEqualTo(1);

        commentService.delete(postId, reply, authorId);
        assertThat(commentService.getComments(postId, authorId).comments()).isEmpty();
        assertThat(postService.getDetail(postId, authorId).commentCount()).isZero();
    }

    // ---- 신고 ----

    @Test
    void 같은_대상을_다시_신고하면_409_내_글_댓글은_400() {
        Long comment = write(viewerId, "댓글", null).id();

        reportService.report(viewerId, report(ReportTargetType.COMMUNITY_POST, postId));
        assertError(() -> reportService.report(viewerId, report(ReportTargetType.COMMUNITY_POST, postId)),
                ReportErrorCode.ALREADY_REPORTED);
        assertError(() -> reportService.report(authorId, report(ReportTargetType.COMMUNITY_POST, postId)),
                ReportErrorCode.CANNOT_REPORT_OWN);
        assertError(() -> reportService.report(viewerId, report(ReportTargetType.COMMUNITY_COMMENT, comment)),
                ReportErrorCode.CANNOT_REPORT_OWN);
        reportService.report(authorId, report(ReportTargetType.COMMUNITY_COMMENT, comment));

        assertThat(count("report")).isEqualTo(2);
    }

    @Test
    void 새_신고_사유로도_신고하고_저장된다() {
        List<ReportReason> newReasons = List.of(ReportReason.SUSPICIOUS_LINK, ReportReason.INAPPROPRIATE_PHOTO,
                ReportReason.HARASSMENT, ReportReason.HATE);
        for (ReportReason reason : newReasons) {
            Long reporter = newMember("reason-" + reason, "신고자" + newReasons.indexOf(reason));
            reportService.report(reporter, new ReportRequest(ReportTargetType.COMMUNITY_POST, postId, reason));
        }

        assertThat(jdbcTemplate.queryForList("select reason from report order by id", String.class))
                .containsExactly("SUSPICIOUS_LINK", "INAPPROPRIATE_PHOTO", "HARASSMENT", "HATE");
    }

    @Test
    void 없거나_삭제된_대상은_404() {
        Long comment = write(viewerId, "댓글", null).id();
        commentService.delete(postId, comment, viewerId);

        assertError(() -> reportService.report(authorId, report(ReportTargetType.COMMUNITY_COMMENT, comment)),
                ReportErrorCode.REPORT_TARGET_NOT_FOUND);
        assertError(() -> reportService.report(viewerId, report(ReportTargetType.COMMUNITY_POST, 999_999L)),
                ReportErrorCode.REPORT_TARGET_NOT_FOUND);
        postService.delete(postId, authorId);
        assertError(() -> reportService.report(viewerId, report(ReportTargetType.COMMUNITY_POST, postId)),
                ReportErrorCode.REPORT_TARGET_NOT_FOUND);
    }

    @Test
    void 살까말까는_볼_수_있는_사람만_신고할_수_있다() {
        Long member = newMember("member", null);
        Long stranger = newMember("stranger", null);
        Long group = newGroup(authorId, member);
        Long privatePost = createShouldIBuy(authorId, null, group);
        Long publicPost = createShouldIBuy(authorId, true, null);
        Long privateComment = shouldIBuyCommentId(privatePost);

        assertError(() -> reportService.report(stranger, report(ReportTargetType.SHOULD_I_BUY, privatePost)),
                ReportErrorCode.REPORT_TARGET_NOT_FOUND);
        assertError(() -> reportService.report(stranger, report(ReportTargetType.SHOULD_I_BUY_COMMENT, privateComment)),
                ReportErrorCode.REPORT_TARGET_NOT_FOUND);
        assertError(() -> reportService.report(authorId, report(ReportTargetType.SHOULD_I_BUY, privatePost)),
                ReportErrorCode.CANNOT_REPORT_OWN);

        reportService.report(member, report(ReportTargetType.SHOULD_I_BUY, privatePost));
        reportService.report(member, report(ReportTargetType.SHOULD_I_BUY_COMMENT, privateComment));
        reportService.report(stranger, report(ReportTargetType.SHOULD_I_BUY, publicPost));
        assertThat(count("report")).isEqualTo(3);
    }

    // ---- 신고 5건 숨김 ----

    @Test
    void 신고가_5건_쌓인_글은_작성자_말고는_어디에서도_보이지_않는다() {
        postService.bookmark(postId, viewerId);
        write(viewerId, "댓글", null);
        reportBy(4, ReportTargetType.COMMUNITY_POST, postId);
        assertThat(feedIds(viewerId)).containsExactly("POST:" + postId);

        reportBy(1, ReportTargetType.COMMUNITY_POST, postId);

        assertThat(feedIds(viewerId)).isEmpty();
        assertThat(ids(feedService.search(viewerId, "장보기", null, 20))).isEmpty();
        assertThat(ids(feedService.getMyBookmarks(viewerId, null, 20))).isEmpty();
        assertThat(ids(feedService.getMyCommentedPosts(viewerId, null, 20))).isEmpty();
        assertError(() -> postService.getDetail(postId, viewerId), CommunityErrorCode.POST_NOT_FOUND);
        assertError(() -> commentService.getComments(postId, viewerId), CommunityErrorCode.POST_NOT_FOUND);
        assertError(() -> write(viewerId, "또 댓글", null), CommunityErrorCode.POST_NOT_FOUND);
        assertError(() -> postService.bookmark(postId, viewerId), CommunityErrorCode.POST_NOT_FOUND);

        assertThat(feedIds(authorId)).containsExactly("POST:" + postId);
        assertThat(ids(feedService.search(authorId, "장보기", null, 20))).containsExactly(postId);
        assertThat(ids(feedService.getMyPosts(authorId, null, 20))).containsExactly(postId);
        assertThat(postService.getDetail(postId, authorId).id()).isEqualTo(postId);
        assertThat(commentService.getComments(postId, authorId).comments()).hasSize(1);
    }

    @Test
    void 신고가_5건_쌓인_살까말까는_커뮤니티_피드에서_빠진다() {
        Long shouldIBuy = createShouldIBuy(authorId, true, null);
        reportBy(5, ReportTargetType.SHOULD_I_BUY, shouldIBuy);

        assertThat(feedIds(viewerId)).containsExactly("POST:" + postId);
        // 같은 시각이면 POST 가 먼저다
        assertThat(feedIds(authorId)).containsExactly("POST:" + postId, "SHOULD_I_BUY:" + shouldIBuy);
    }

    @Test
    void 신고가_5건_쌓인_댓글은_숨기고_답글이_있으면_자리표시로_남긴다() {
        Long reported = write(viewerId, "신고될 댓글", null).id();
        Long reply = write(authorId, "답글", reported).id();
        Long reportedAlone = write(viewerId, "답글 없는 신고 댓글", null).id();
        Long normal = write(authorId, "멀쩡한 댓글", null).id();
        reportBy(5, ReportTargetType.COMMUNITY_COMMENT, reported);
        reportBy(5, ReportTargetType.COMMUNITY_COMMENT, reportedAlone);

        CommunityCommentListResponse seenByAuthor = commentService.getComments(postId, authorId);
        assertThat(seenByAuthor.comments()).extracting(CommunityCommentResponse::id).containsExactly(reported, normal);
        CommunityCommentResponse placeholder = seenByAuthor.comments().get(0);
        assertThat(placeholder.isHidden()).isTrue();
        assertThat(placeholder.content()).isNull();
        assertThat(placeholder.author()).isNull();
        assertThat(placeholder.replies()).extracting(CommunityCommentResponse::id).containsExactly(reply);
        assertThat(seenByAuthor.commentCount()).isEqualTo(2);

        // 댓글 작성자 본인에게는 그대로 보인다
        CommunityCommentListResponse seenByWriter = commentService.getComments(postId, viewerId);
        assertThat(seenByWriter.comments()).extracting(CommunityCommentResponse::id)
                .containsExactly(reported, reportedAlone, normal);
        assertThat(seenByWriter.comments()).noneMatch(CommunityCommentResponse::isHidden);
        assertThat(seenByWriter.comments().get(0).content()).isEqualTo("신고될 댓글");
    }

    // ---- 댓글 단 글 ----

    @Test
    void 댓글_단_글은_내가_마지막으로_댓글_단_순서이고_삭제한_댓글만_있으면_빠진다() {
        Long older = postId;
        clock.advance(Duration.ofMinutes(1));
        Long newer = createPost(authorId, "새 글");
        Long deletedOnly = createPost(authorId, "댓글 지운 글");

        clock.advance(Duration.ofMinutes(1));
        write(viewerId, newer, "새 글 댓글");
        clock.advance(Duration.ofMinutes(1));
        write(viewerId, older, "옛 글 댓글");
        Long removed = write(viewerId, deletedOnly, "지울 댓글");
        commentService.delete(deletedOnly, removed, viewerId);
        write(authorId, newer, "남이 단 댓글은 상관없음");

        assertThat(ids(feedService.getMyCommentedPosts(viewerId, null, 20))).containsExactly(older, newer);
        CommunityPostListResponse page1 = feedService.getMyCommentedPosts(viewerId, null, 1);
        assertThat(ids(page1)).containsExactly(older);
        assertThat(page1.hasNext()).isTrue();
        CommunityPostListResponse page2 = feedService.getMyCommentedPosts(viewerId, page1.nextCursor(), 1);
        assertThat(ids(page2)).containsExactly(newer);
        assertThat(page2.hasNext()).isFalse();
    }

    // ---- N+1 ----

    @Test
    void 댓글_목록_쿼리_수는_댓글_수와_상관없다() {
        Long third = newMember("third", null);
        for (int i = 0; i < 2; i++) {
            Long parent = writeWithImages(viewerId, "댓글" + i, List.of("https://img/" + i), null).id();
            write(authorId, "답글" + i, parent);
        }
        long small = countQueries(() -> commentService.getComments(postId, third));

        for (int i = 0; i < 10; i++) {
            Long parent = writeWithImages(viewerId, "더" + i, List.of("https://img/m" + i), null).id();
            write(authorId, "답글" + i, parent);
        }
        Long reported = write(viewerId, "신고", null).id();
        reportBy(5, ReportTargetType.COMMUNITY_COMMENT, reported);
        long large = countQueries(() -> assertThat(commentService.getComments(postId, third).comments())
                .hasSize(12));

        // 글 · 글 신고 수 · 글 작성자 차단 여부 / 댓글+작성자 / 사진 / 댓글 신고 / 차단한 작성자 / 댓글 수
        assertThat(large).isEqualTo(small).isLessThanOrEqualTo(8);

        long commented = countQueries(() -> feedService.getMyCommentedPosts(viewerId, null, 20));
        assertThat(commented).isLessThanOrEqualTo(4);
    }

    // ---- helpers ----

    private Long newMember(String providerId, String communityNickname) {
        Member member = Member.create(Provider.KAKAO, providerId, providerId, null);
        if (communityNickname != null) {
            member.updateCommunityNickname(communityNickname);
        }
        return memberRepository.save(member).getId();
    }

    private Long createPost(Long memberId, String title) {
        return postService.create(memberId, new CommunityPostRequest(CommunityTopic.FREE, title, "내용", List.of()))
                .id();
    }

    private CommunityCommentResponse write(Long memberId, String content, Long parentId) {
        return commentService.create(postId, memberId, request(content, parentId));
    }

    private Long write(Long memberId, Long targetPostId, String content) {
        return commentService.create(targetPostId, memberId, request(content, null)).id();
    }

    private CommunityCommentResponse writeWithImages(Long memberId, String content, List<String> imageUrls,
                                                     Long parentId) {
        return commentService.create(postId, memberId, new CommunityCommentCreateRequest(content, imageUrls, parentId));
    }

    private static CommunityCommentCreateRequest request(String content, Long parentId) {
        return new CommunityCommentCreateRequest(content, null, parentId);
    }

    private static ReportRequest report(ReportTargetType type, Long targetId) {
        return new ReportRequest(type, targetId, ReportReason.SPAM);
    }

    /** 새 회원 count 명이 각각 신고한다. */
    private void reportBy(int count, ReportTargetType type, Long targetId) {
        for (int i = 0; i < count; i++) {
            Long reporter = newMember("reporter-" + INVITE_SEQ.incrementAndGet(), null);
            reportService.report(reporter, report(type, targetId));
        }
    }

    private Long newGroup(Long owner, Long... others) {
        return tx.execute(status -> {
            GroupRoom group = GroupRoom.create("G", null, "RPT" + INVITE_SEQ.incrementAndGet());
            em.persist(group);
            em.persist(GroupMember.create(group, em.find(Member.class, owner)));
            for (Long other : others) {
                em.persist(GroupMember.create(group, em.find(Member.class, other)));
            }
            return group.getId();
        });
    }

    /** communityPublic 은 작성 API 연결 전이라 DB 에 직접 넣는다. */
    private Long createShouldIBuy(Long memberId, Boolean communityPublic, Long groupId) {
        Long id = tx.execute(status -> {
            ShouldIBuyPost post = ShouldIBuyPost.builder()
                    .author(em.find(Member.class, memberId))
                    .type(ShouldIBuyType.BUY_OR_NOT)
                    .title("살까말까")
                    .closesAt(LocalDateTime.ofInstant(clock.instant(), SEOUL).plusDays(1))
                    .build();
            em.persist(post);
            em.persist(ShouldIBuyProduct.create(post, "A", 1000, null, List.of(), 0));
            if (groupId != null) {
                em.persist(ShouldIBuyShare.create(post, em.find(GroupRoom.class, groupId)));
            }
            em.persist(ShouldIBuyComment.create(post, null, em.find(Member.class, memberId), "댓글",
                    CommentVisibility.ALL, null, null, null));
            return post.getId();
        });
        jdbcTemplate.update("update should_i_buy_post set community_public = ? where id = ?", communityPublic, id);
        return id;
    }

    private Long shouldIBuyCommentId(Long shouldIBuyId) {
        return jdbcTemplate.queryForObject("select id from should_i_buy_comment where should_i_buy_post_id = ?",
                Long.class, shouldIBuyId);
    }

    private List<String> feedIds(Long viewer) {
        List<String> keys = new ArrayList<>();
        for (CommunityFeedItemResponse item : feedService.getFeed(viewer, CommunityFeedTab.ALL, null, 20).items()) {
            keys.add(item.type() + ":" + (item.type() == CommunityFeedItemType.POST
                    ? item.post().id() : item.shouldIBuy().id()));
        }
        return keys;
    }

    private static List<Long> ids(CommunityPostListResponse response) {
        return response.items().stream().map(CommunityPostSummaryResponse::id).toList();
    }

    private long count(String table) {
        return jdbcTemplate.queryForObject("select count(*) from " + table, Long.class);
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
