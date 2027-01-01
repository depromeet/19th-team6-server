package com.example.demo.service.shouldibuy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.demo.dto.shouldibuy.CommentCreateRequest;
import com.example.demo.dto.shouldibuy.CommentListResponse;
import com.example.demo.dto.shouldibuy.CommentResponse;
import com.example.demo.dto.shouldibuy.DecisionOutcome;
import com.example.demo.dto.shouldibuy.DecisionRequest;
import com.example.demo.dto.shouldibuy.MyVoteResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyCreateRequest;
import com.example.demo.dto.shouldibuy.ShouldIBuyDuration;
import com.example.demo.dto.shouldibuy.ShouldIBuyGroupResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyProductRequest;
import com.example.demo.dto.shouldibuy.VoteChoice;
import com.example.demo.dto.shouldibuy.VoteRequest;
import com.example.demo.entity.group.GroupMember;
import com.example.demo.entity.group.GroupRoom;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.Provider;
import com.example.demo.entity.shouldibuy.CommentVisibility;
import com.example.demo.entity.shouldibuy.ShouldIBuyType;
import com.example.demo.exception.shouldibuy.ShouldIBuyErrorCode;
import com.example.demo.global.config.JpaAuditingConfig;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.exception.CommonErrorCode;
import com.example.demo.global.exception.ErrorCode;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.service.group.ChatMessageRecorder;
import com.example.demo.service.group.GroupMemberValidator;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.time.Instant;
import java.time.LocalDateTime;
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
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 실제 DB(H2)에서 살까말까 댓글의 공개범위 · 가림 · 투표 스냅샷 · 답글 · 삭제를 검증한다.
 * <pre>
 * 그룹 A: 글 작성자, friend, friend2      그룹 B: 글 작성자, other      (글은 A, B 에 공유)
 * → friend 와 other 는 둘 다 글을 볼 수 있지만 함께 속한 그룹이 없다.
 * </pre>
 */
@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({ShouldIBuyCommentService.class, ShouldIBuyService.class, ShouldIBuyAssembler.class,
        ShouldIBuyAccessValidator.class, com.example.demo.service.report.ReportVisibility.class, GroupMemberValidator.class, ChatMessageRecorder.class, JpaAuditingConfig.class,
        ShouldIBuyServiceJpaTest.ClockConfig.class})
class ShouldIBuyCommentServiceJpaTest {

    private static final Instant START = Instant.parse("2026-12-18T03:00:00Z");
    private static final LocalDateTime NOW = LocalDateTime.ofInstant(START, ZoneId.of("Asia/Seoul"));
    private static final AtomicInteger INVITE_SEQ = new AtomicInteger(5000);
    private static final String SECRET = "비밀 댓글 원문";
    private static final String SECRET_IMAGE = "https://img/secret.png";

    @Autowired
    private ShouldIBuyCommentService commentService;
    @Autowired
    private ShouldIBuyService shouldIBuyService;
    @Autowired
    private MemberRepository memberRepository;
    @Autowired
    private ShouldIBuyServiceJpaTest.MutableClock clock;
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
    private Long friendId;
    private Long friend2Id;
    private Long otherId;
    private Long strangerId;
    private Long groupA;
    private Long groupB;
    private Long postId;

    @BeforeEach
    void setUp() {
        clock.set(START);
        tx = new TransactionTemplate(transactionManager);
        authorId = newMember("author");
        friendId = newMember("friend");
        friend2Id = newMember("friend2");
        otherId = newMember("other");
        strangerId = newMember("stranger");
        groupA = newGroup("A", authorId, friendId, friend2Id);
        groupB = newGroup("B", authorId, otherId);
        postId = createPost(List.of(groupA, groupB));
    }

    @AfterEach
    void tearDown() {
        for (String table : List.of("should_i_buy_vote", "should_i_buy_comment_image")) {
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

    // ---- 공개범위 ----

    @Test
    void 멤버만_댓글은_작성자_글_작성자_같은_그룹_멤버에게만_보인다() {
        Long commentId = write(friendId, SECRET, List.of(SECRET_IMAGE), CommentVisibility.MEMBERS_ONLY, null).id();

        assertThat(only(friendId).isPrivate()).isFalse();
        assertThat(only(authorId).isPrivate()).isFalse();
        assertThat(only(friend2Id).isPrivate()).isFalse();
        CommentResponse privateComment = only(otherId);
        assertThat(privateComment.isPrivate()).isTrue();
        assertThat(privateComment.id()).isEqualTo(commentId);
        assertThat(privateComment.visibility()).isEqualTo(CommentVisibility.MEMBERS_ONLY);

        // other 가 그룹 A 에 들어오면 friend 와 함께 속한 그룹이 생겨서 보인다
        join(groupA, otherId);
        assertThat(only(otherId).isPrivate()).isFalse();
    }

    @Test
    void 전체_공개_댓글은_글에_접근할_수_있는_모두에게_보인다() {
        write(friendId, "전체 공개", List.of(), CommentVisibility.ALL, null);

        for (Long viewer : List.of(authorId, friendId, friend2Id, otherId)) {
            assertThat(only(viewer).isPrivate()).isFalse();
            assertThat(only(viewer).content()).isEqualTo("전체 공개");
        }
        assertError(() -> commentService.getComments(postId, strangerId),
                ShouldIBuyErrorCode.SHOULD_I_BUY_ACCESS_DENIED);
        assertError(() -> commentService.create(postId, strangerId, request("x", null)),
                ShouldIBuyErrorCode.SHOULD_I_BUY_ACCESS_DENIED);
    }

    @Test
    void 가린_응답에는_원문이_없다() {
        shouldIBuyService.vote(postId, friendId, new VoteRequest(VoteChoice.BUY, null));
        write(friendId, SECRET, List.of(SECRET_IMAGE), CommentVisibility.MEMBERS_ONLY, null);
        shouldIBuyService.vote(postId, friendId, new VoteRequest(VoteChoice.NOT_BUY, null));

        CommentResponse privateComment = only(otherId);

        assertThat(privateComment.isPrivate()).isTrue();
        assertThat(privateComment.author()).isNull();
        assertThat(privateComment.isPostAuthor()).isFalse();
        assertThat(privateComment.isMine()).isFalse();
        assertThat(privateComment.groups()).isEmpty();
        assertThat(privateComment.votedChoice()).isNull();
        assertThat(privateComment.voteChanged()).isFalse();
        assertThat(privateComment.content()).isNull();
        assertThat(privateComment.imageUrls()).isEmpty();
        assertThat(privateComment.createdAt()).isEqualTo(NOW);
        assertThat(privateComment.toString()).doesNotContain(SECRET, SECRET_IMAGE, "friend", "BUY");
    }

    @Test
    void 가려진_댓글의_답글은_전체_공개여도_같이_가린다() {
        Long parentId = write(friendId, SECRET, List.of(), CommentVisibility.MEMBERS_ONLY, null).id();
        write(authorId, "글 작성자의 전체 공개 답글", List.of(), CommentVisibility.ALL, parentId);

        CommentResponse parentForOther = only(otherId);
        assertThat(parentForOther.replies()).hasSize(1);
        CommentResponse reply = parentForOther.replies().get(0);
        assertThat(reply.isPrivate()).isTrue();
        assertThat(reply.content()).isNull();
        assertThat(reply.author()).isNull();

        assertThat(only(friend2Id).replies().get(0).content()).isEqualTo("글 작성자의 전체 공개 답글");
    }

    @Test
    void 보이는_댓글의_멤버만_답글은_자기_공개범위를_따른다() {
        Long parentId = write(otherId, "전체 공개 부모", List.of(), CommentVisibility.ALL, null).id();
        write(friendId, SECRET, List.of(), CommentVisibility.MEMBERS_ONLY, parentId);

        CommentResponse forOther = only(otherId);
        assertThat(forOther.isPrivate()).isFalse();
        assertThat(forOther.replies().get(0).isPrivate()).isTrue();
        assertThat(only(friend2Id).replies().get(0).isPrivate()).isFalse();
    }

    @Test
    void 그룹은_공유된_그룹과_작성자의_그룹_교집합이고_글_작성자가_아니면_내_그룹으로_좁힌다() {
        write(authorId, "작성자 댓글", List.of(), CommentVisibility.ALL, null);

        assertThat(only(authorId).groups()).extracting(ShouldIBuyGroupResponse::groupId)
                .containsExactly(groupA, groupB);
        assertThat(only(friendId).groups()).extracting(ShouldIBuyGroupResponse::groupId).containsExactly(groupA);
        assertThat(only(otherId).groups()).extracting(ShouldIBuyGroupResponse::groupId).containsExactly(groupB);
        assertThat(only(authorId).isPostAuthor()).isTrue();
        assertThat(only(friendId).isPostAuthor()).isTrue();
        assertThat(only(friendId).isMine()).isFalse();
    }

    // ---- 투표 스냅샷 ----

    @Test
    void 작성_당시_투표를_저장하고_지금_투표와_다르면_voteChanged() {
        shouldIBuyService.vote(postId, friendId, new VoteRequest(VoteChoice.BUY, null));
        CommentResponse created = write(friendId, "사", List.of(), CommentVisibility.ALL, null);
        assertThat(created.votedChoice()).isEqualTo(new MyVoteResponse(VoteChoice.BUY, null));
        assertThat(created.voteChanged()).isFalse();

        shouldIBuyService.vote(postId, friendId, new VoteRequest(VoteChoice.NOT_BUY, null));
        CommentResponse changed = only(authorId);
        assertThat(changed.votedChoice()).isEqualTo(new MyVoteResponse(VoteChoice.BUY, null));
        assertThat(changed.voteChanged()).isTrue();

        shouldIBuyService.vote(postId, friendId, new VoteRequest(VoteChoice.BUY, null));
        assertThat(only(authorId).voteChanged()).isFalse();

        shouldIBuyService.cancelVote(postId, friendId);
        assertThat(only(authorId).voteChanged()).isTrue();
    }

    @Test
    void 투표_전에_쓴_댓글은_나중에_투표해도_voteChanged가_아니다() {
        write(friendId, "고민되네", List.of(), CommentVisibility.ALL, null);
        shouldIBuyService.vote(postId, friendId, new VoteRequest(VoteChoice.BUY, null));

        CommentResponse comment = only(authorId);
        assertThat(comment.votedChoice()).isNull();
        assertThat(comment.voteChanged()).isFalse();
    }

    @Test
    void 뭐살까는_투표한_상품을_스냅샷으로_저장한다() {
        Long choiceId = shouldIBuyService.create(authorId, new ShouldIBuyCreateRequest(ShouldIBuyType.CHOICE, "뭐 살까",
                null, List.of(new ShouldIBuyProductRequest("A", 1000, null, List.of()),
                        new ShouldIBuyProductRequest("B", 2000, null, List.of())),
                List.of(groupA), ShouldIBuyDuration.H24)).shouldIBuy().id();
        List<Long> products = shouldIBuyService.getDetail(choiceId, friendId).shouldIBuy().products().stream()
                .map(p -> p.id()).toList();
        shouldIBuyService.vote(choiceId, friendId, new VoteRequest(VoteChoice.PRODUCT, products.get(0)));

        CommentResponse created = commentService.create(choiceId, friendId, request("A!", null));
        shouldIBuyService.vote(choiceId, friendId, new VoteRequest(VoteChoice.PRODUCT, products.get(1)));

        assertThat(created.votedChoice()).isEqualTo(new MyVoteResponse(VoteChoice.PRODUCT, products.get(0)));
        CommentResponse listed = commentService.getComments(choiceId, authorId).comments().get(0);
        assertThat(listed.voteChanged()).isTrue();
    }

    // ---- 답글 제한 / 입력 ----

    @Test
    void 답글에_답글을_달면_최상위_댓글_아래에_저장하고_답한_사람을_멘션한다() {
        Long parentId = write(friendId, "부모", List.of(), CommentVisibility.ALL, null).id();
        Long replyId = write(otherId, "답글", List.of(), CommentVisibility.ALL, parentId).id();

        CommentResponse created = write(friendId, "답글의 답글", List.of(), CommentVisibility.ALL, replyId);

        assertThat(created.mention().memberId()).isEqualTo(otherId);
        assertThat(created.mention().nickname()).isEqualTo("other");
        assertThat(jdbcTemplate.queryForObject("select parent_id from should_i_buy_comment where id = ?", Long.class,
                created.id())).isEqualTo(parentId);
        assertThat(jdbcTemplate.queryForObject("select mentioned_member_id from should_i_buy_comment where id = ?",
                Long.class, created.id())).isEqualTo(otherId);
        CommentResponse parent = only(authorId);
        assertThat(parent.mention()).isNull();
        assertThat(parent.replies()).extracting(CommentResponse::id).containsExactly(replyId, created.id());
        assertThat(parent.replies().get(0).mention()).isNull();
        assertThat(parent.replies().get(1).mention().nickname()).isEqualTo("other");
        assertThat(parent.replies().get(1).replies()).isEmpty();
        assertCount(3);
    }

    @Test
    void 최상위_댓글에_단_답글은_멘션이_없다() {
        Long parentId = write(friendId, "부모", List.of(), CommentVisibility.ALL, null).id();

        assertThat(write(otherId, "답글", List.of(), CommentVisibility.ALL, parentId).mention()).isNull();
        assertThat(only(friendId).replies()).singleElement().satisfies(reply -> assertThat(reply.mention()).isNull());
    }

    @Test
    void 멘션_대상이_탈퇴하면_탈퇴한_뭉치로_보인다() {
        Long parentId = write(friendId, "부모", List.of(), CommentVisibility.ALL, null).id();
        Long replyId = write(otherId, "답글", List.of(), CommentVisibility.ALL, parentId).id();
        write(friendId, "답글의 답글", List.of(), CommentVisibility.ALL, replyId);

        commentService.delete(postId, replyId, otherId);
        tx.executeWithoutResult(status -> em.find(Member.class, otherId).withdraw(NOW));

        assertThat(only(authorId).replies()).singleElement().satisfies(reply -> {
            assertThat(reply.mention().memberId()).isEqualTo(otherId);
            assertThat(reply.mention().nickname()).isEqualTo(Member.WITHDRAWN_NICKNAME);
        });
    }

    @Test
    void 가려진_답글은_멘션도_비운다() {
        Long parentId = write(friendId, "부모", List.of(), CommentVisibility.ALL, null).id();
        Long replyId = write(authorId, "답글", List.of(), CommentVisibility.ALL, parentId).id();
        write(friend2Id, SECRET, List.of(), CommentVisibility.MEMBERS_ONLY, replyId);

        CommentResponse hidden = only(otherId).replies().get(1);
        assertThat(hidden.isPrivate()).isTrue();
        assertThat(hidden.mention()).isNull();
        assertThat(only(friendId).replies().get(1).mention().nickname()).isEqualTo("author");
    }

    @Test
    void 다른_글의_댓글_부모가_삭제된_답글에는_답글을_달_수_없다() {
        Long parentId = write(friendId, "부모", List.of(), CommentVisibility.ALL, null).id();
        Long replyId = write(otherId, "답글", List.of(), CommentVisibility.ALL, parentId).id();
        Long otherPost = createPost(List.of(groupA));
        Long otherPostComment = commentService.create(otherPost, friendId, request("다른 글", null)).id();

        assertError(() -> commentService.create(otherPost, friendId, request("다른 글의 답글", replyId)),
                ShouldIBuyErrorCode.INVALID_PARENT_COMMENT);
        commentService.delete(postId, parentId, friendId);
        assertError(() -> commentService.create(postId, friendId, request("부모가 삭제된 답글의 답글", replyId)),
                ShouldIBuyErrorCode.INVALID_PARENT_COMMENT);
        assertError(() -> commentService.create(postId, friendId, request("다른 글의 부모", otherPostComment)),
                ShouldIBuyErrorCode.INVALID_PARENT_COMMENT);
        assertError(() -> commentService.create(postId, friendId, request("없는 부모", 999_999L)),
                ShouldIBuyErrorCode.INVALID_PARENT_COMMENT);
    }

    @Test
    void 글과_사진_중_하나는_필수이고_사진만_있어도_된다() {
        assertError(() -> commentService.create(postId, friendId,
                new CommentCreateRequest("   ", List.of(), CommentVisibility.ALL, null)),
                CommonErrorCode.INVALID_INPUT_VALUE);

        CommentResponse photoOnly = commentService.create(postId, friendId,
                new CommentCreateRequest(null, List.of("https://img/1", "https://img/2"), CommentVisibility.ALL, null));
        assertThat(photoOnly.content()).isNull();
        assertThat(photoOnly.imageUrls()).containsExactly("https://img/1", "https://img/2");
        assertThat(photoOnly.createdAt()).isEqualTo(NOW);
    }

    @Test
    void 마감된_글에도_댓글을_쓸_수_있다() {
        shouldIBuyService.decide(postId, authorId, new DecisionRequest(DecisionOutcome.NOT_BOUGHT, null, null));

        assertThat(commentService.create(postId, friendId, request("아쉽다", null)).content()).isEqualTo("아쉽다");
    }

    // ---- 삭제 / 개수 ----

    @Test
    void 삭제는_본인만_하고_부모를_지우면_답글도_숨겨지며_개수에서_빠진다() {
        Long parentId = write(friendId, "부모", List.of(), CommentVisibility.ALL, null).id();
        Long reply1 = write(otherId, "답글1", List.of(), CommentVisibility.ALL, parentId).id();
        write(authorId, "답글2", List.of(), CommentVisibility.ALL, parentId);
        write(otherId, SECRET, List.of(), CommentVisibility.MEMBERS_ONLY, null);
        assertCount(4);   // 가려진 댓글도 개수에 포함

        assertError(() -> commentService.delete(postId, reply1, friendId), ShouldIBuyErrorCode.NOT_COMMENT_WRITER);
        assertError(() -> commentService.delete(postId + 999, reply1, otherId), ShouldIBuyErrorCode.COMMENT_NOT_FOUND);

        commentService.delete(postId, reply1, otherId);
        assertCount(3);
        assertError(() -> commentService.delete(postId, reply1, otherId), ShouldIBuyErrorCode.COMMENT_NOT_FOUND);

        commentService.delete(postId, parentId, friendId);
        assertCount(1);
        CommentListResponse list = commentService.getComments(postId, friend2Id);
        assertThat(list.comments()).hasSize(1);
        assertThat(list.comments().get(0).isPrivate()).isTrue();
        assertThat(jdbcTemplate.queryForObject("select deleted_at from should_i_buy_comment where id = ?",
                LocalDateTime.class, parentId)).isEqualTo(NOW);
    }

    // ---- N+1 ----

    @Test
    void 댓글_조회_쿼리_수는_댓글_수와_상관없다() {
        Long first = write(friendId, "첫 댓글", List.of("https://img/1"), CommentVisibility.MEMBERS_ONLY, null).id();
        long one = countQueries(() -> commentService.getComments(postId, otherId));

        shouldIBuyService.vote(postId, friendId, new VoteRequest(VoteChoice.BUY, null));
        shouldIBuyService.vote(postId, otherId, new VoteRequest(VoteChoice.NOT_BUY, null));
        for (Long writer : List.of(friendId, friend2Id, otherId, authorId)) {
            Long parent = write(writer, "댓글", List.of("https://img/a", "https://img/b"), CommentVisibility.ALL,
                    null).id();
            Long reply = write(otherId, "답글", List.of(), CommentVisibility.MEMBERS_ONLY, parent).id();
            write(writer, "답글의 답글", List.of(), CommentVisibility.ALL, reply);
        }
        write(friend2Id, "답글", List.of(), CommentVisibility.ALL, first);
        long many = countQueries(() -> commentService.getComments(postId, otherId));

        assertThat(commentService.getComments(postId, otherId).commentCount()).isEqualTo(14);
        assertThat(many).isEqualTo(one);
    }

    // ---- helpers ----

    private CommentResponse write(Long writerId, String content, List<String> images, CommentVisibility visibility,
                                  Long parentId) {
        return commentService.create(postId, writerId, new CommentCreateRequest(content, images, visibility, parentId));
    }

    private static CommentCreateRequest request(String content, Long parentId) {
        return new CommentCreateRequest(content, null, CommentVisibility.ALL, parentId);
    }

    /** 최상위 댓글이 하나일 때 그 댓글 */
    private CommentResponse only(Long viewerId) {
        List<CommentResponse> comments = commentService.getComments(postId, viewerId).comments();
        assertThat(comments).hasSize(1);
        return comments.get(0);
    }

    private void assertCount(long expected) {
        assertThat(commentService.getComments(postId, friendId).commentCount()).isEqualTo(expected);
        assertThat(shouldIBuyService.getDetail(postId, friendId).shouldIBuy().commentCount()).isEqualTo(expected);
        assertThat(shouldIBuyService.getList(friendId).groupItems().get(0).commentCount())
                .isEqualTo(expected);
    }

    private Long createPost(List<Long> groupIds) {
        return shouldIBuyService.create(authorId, new ShouldIBuyCreateRequest(ShouldIBuyType.BUY_OR_NOT, "에어팟 살까",
                null, List.of(new ShouldIBuyProductRequest(null, 359000, null, List.of())), groupIds,
                ShouldIBuyDuration.H24)).shouldIBuy().id();
    }

    private Long newMember(String providerId) {
        return memberRepository.save(Member.create(Provider.KAKAO, providerId, providerId, null)).getId();
    }

    private Long newGroup(String name, Long owner, Long... others) {
        return tx.execute(status -> {
            GroupRoom group = GroupRoom.create(name, null, "CMNT" + INVITE_SEQ.incrementAndGet());
            em.persist(group);
            em.persist(GroupMember.create(group, em.find(Member.class, owner)));
            for (Long other : others) {
                em.persist(GroupMember.create(group, em.find(Member.class, other)));
            }
            return group.getId();
        });
    }

    private void join(Long groupId, Long memberId) {
        tx.executeWithoutResult(status -> em.persist(
                GroupMember.create(em.find(GroupRoom.class, groupId), em.find(Member.class, memberId))));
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
