package com.example.demo.service.community;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.demo.dto.community.CommunityFeedItemResponse;
import com.example.demo.dto.community.CommunityFeedItemType;
import com.example.demo.dto.community.CommunityFeedResponse;
import com.example.demo.dto.community.CommunityFeedTab;
import com.example.demo.dto.community.CommunityPostDetailResponse;
import com.example.demo.dto.community.CommunityPostListResponse;
import com.example.demo.dto.community.CommunityPostRequest;
import com.example.demo.dto.community.CommunityPostSummaryResponse;
import com.example.demo.dto.community.CommunityShouldIBuySummaryResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyState;
import com.example.demo.entity.community.CommunityComment;
import com.example.demo.entity.community.CommunityPost;
import com.example.demo.entity.community.CommunityTopic;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.Provider;
import com.example.demo.entity.report.Report;
import com.example.demo.entity.report.ReportReason;
import com.example.demo.entity.report.ReportTargetType;
import com.example.demo.entity.shouldibuy.CommentVisibility;
import com.example.demo.entity.shouldibuy.ShouldIBuyComment;
import com.example.demo.entity.shouldibuy.ShouldIBuyPost;
import com.example.demo.entity.shouldibuy.ShouldIBuyProduct;
import com.example.demo.entity.shouldibuy.ShouldIBuyType;
import com.example.demo.exception.community.CommunityErrorCode;
import com.example.demo.exception.member.MemberErrorCode;
import com.example.demo.global.config.JpaAuditingConfig;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.exception.CommonErrorCode;
import com.example.demo.global.exception.ErrorCode;
import com.example.demo.repository.community.CommunityBookmarkRepository;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.service.member.MemberService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.hibernate.SessionFactory;
import org.hibernate.exception.ConstraintViolationException;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 실제 DB(H2)에서 커뮤니티 글 · 피드 · 북마크 · 검색 · 커뮤니티 닉네임을 검증한다.
 * createdAt 은 Clock 기준이라 clock 을 움직여 순서를 정하고, 같은 시각 글로 커서 동점 처리를 확인한다.
 * 동시 북마크는 실제 커밋이 중요하므로 테스트 트랜잭션 없이 실행하고 직접 정리한다.
 */
@DataJpaTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@Import({CommunityPostService.class, CommunityFeedService.class, CommunityAssembler.class, MemberService.class,
        CommunityPostReader.class, com.example.demo.service.report.ReportVisibility.class,
        JpaAuditingConfig.class, CommunityServiceJpaTest.ClockConfig.class})
class CommunityServiceJpaTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final Instant START = Instant.parse("2026-12-27T03:00:00Z");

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
    private CommunityPostService postService;
    @Autowired
    private CommunityFeedService feedService;
    @Autowired
    private MemberService memberService;
    @Autowired
    private MemberRepository memberRepository;
    @Autowired
    private CommunityBookmarkRepository bookmarkRepository;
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

    private TransactionTemplate tx;
    private Long authorId;
    private Long otherId;

    @BeforeEach
    void setUp() {
        clock.set(START);
        tx = new TransactionTemplate(transactionManager);
        authorId = newMember("author", "작성자");
        otherId = newMember("other", "다른사람");
    }

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("delete from community_comment_image");
        jdbcTemplate.update("update community_comment set parent_id = null");
        jdbcTemplate.update("update should_i_buy_comment set parent_id = null");
        for (String table : List.of("community_comment", "community_bookmark", "community_post_image",
                "community_post", "report", "should_i_buy_comment", "should_i_buy_product_image",
                "should_i_buy_product", "should_i_buy_post", "member")) {
            jdbcTemplate.update("delete from " + table);
        }
    }

    // ---- 작성 ----

    @Test
    void 작성하면_상세를_돌려준다() {
        CommunityPostDetailResponse created = postService.create(authorId, request(CommunityTopic.SAVING_TIP, "제목",
                "내용", List.of("https://img/1", "https://img/2")));

        assertThat(created.author().communityNickname()).isEqualTo("작성자");
        assertThat(created.isMine()).isTrue();
        assertThat(created.topic()).isEqualTo(CommunityTopic.SAVING_TIP);
        assertThat(created.imageUrls()).containsExactly("https://img/1", "https://img/2");
        assertThat(created.commentCount()).isZero();
        assertThat(created.isBookmarked()).isFalse();
        assertThat(created.createdAt()).isEqualTo(java.time.LocalDateTime.ofInstant(START, SEOUL));

        CommunityPostDetailResponse seenByOther = postService.getDetail(created.id(), otherId);
        assertThat(seenByOther.isMine()).isFalse();
        assertThat(seenByOther.author().memberId()).isEqualTo(authorId);
    }

    @Test
    void 커뮤니티_닉네임이_없으면_작성은_409() {
        Long noNickname = newMember("nobody", null);

        assertError(() -> postService.create(noNickname, request(CommunityTopic.FREE, "제목", "내용", List.of())),
                CommunityErrorCode.COMMUNITY_NICKNAME_REQUIRED);
        assertThat(count("community_post")).isZero();
    }

    @Test
    void 엔티티_규칙을_어기면_400() {
        assertError(() -> postService.create(authorId, request(CommunityTopic.FREE, "가".repeat(41), "내용", List.of())),
                CommonErrorCode.INVALID_INPUT_VALUE);
        assertError(() -> postService.create(authorId, request(CommunityTopic.FREE, "제목", "가".repeat(1001),
                List.of())), CommonErrorCode.INVALID_INPUT_VALUE);
        assertError(() -> postService.create(authorId, request(CommunityTopic.FREE, "제목", "내용",
                List.of("https://a", "https://b", "https://c", "https://d"))), CommonErrorCode.INVALID_INPUT_VALUE);
    }

    // ---- 수정 · 삭제 ----

    @Test
    void 수정은_전체_값으로_바꾸고_사진은_교체한다() {
        Long postId = createPost(CommunityTopic.FREE, "제목", "내용", List.of("https://img/1", "https://img/2"));

        CommunityPostDetailResponse updated = postService.update(postId, authorId,
                request(CommunityTopic.QUESTION, "새 제목", "새 내용", List.of("https://img/3")));

        assertThat(updated.topic()).isEqualTo(CommunityTopic.QUESTION);
        assertThat(updated.title()).isEqualTo("새 제목");
        assertThat(updated.content()).isEqualTo("새 내용");
        assertThat(updated.imageUrls()).containsExactly("https://img/3");
        assertThat(postService.getDetail(postId, authorId).imageUrls()).containsExactly("https://img/3");
        assertThat(count("community_post_image")).isEqualTo(1);
    }

    @Test
    void 남의_글_수정_삭제는_403() {
        Long postId = createPost(CommunityTopic.FREE, "제목", "내용", List.of());

        assertError(() -> postService.update(postId, otherId, request(CommunityTopic.FREE, "남", "남", List.of())),
                CommunityErrorCode.NOT_POST_AUTHOR);
        assertError(() -> postService.delete(postId, otherId), CommunityErrorCode.NOT_POST_AUTHOR);
        assertThat(postService.getDetail(postId, authorId).title()).isEqualTo("제목");
    }

    @Test
    void 삭제는_soft_delete_이고_어디에서도_보이지_않는다() {
        Long postId = createPost(CommunityTopic.FREE, "장보기 후기", "내용", List.of());
        postService.bookmark(postId, otherId);

        postService.delete(postId, authorId);

        assertThat(jdbcTemplate.queryForObject("select deleted_at is not null from community_post where id = ?",
                Boolean.class, postId)).isTrue();
        assertError(() -> postService.getDetail(postId, authorId), CommunityErrorCode.POST_NOT_FOUND);
        assertError(() -> postService.delete(postId, authorId), CommunityErrorCode.POST_NOT_FOUND);
        assertError(() -> postService.bookmark(postId, otherId), CommunityErrorCode.POST_NOT_FOUND);
        assertThat(feedService.getFeed(authorId, CommunityFeedTab.ALL, null, 20).items()).isEmpty();
        assertThat(feedService.search(authorId, "장보기", null, 20).items()).isEmpty();
        assertThat(feedService.getMyPosts(authorId, null, 20).items()).isEmpty();
        assertThat(feedService.getMyBookmarks(otherId, null, 20).items()).isEmpty();
    }

    // ---- 댓글 수 ----

    @Test
    void 댓글_수는_삭제된_댓글을_빼고_삭제된_부모의_답글은_센다() {
        Long postId = createPost(CommunityTopic.FREE, "제목", "내용", List.of());
        Long parentId = tx.execute(status -> {
            CommunityPost post = em.find(CommunityPost.class, postId);
            Member other = em.find(Member.class, otherId);
            CommunityComment parent = CommunityComment.create(post, null, other, "댓글", null);
            em.persist(parent);
            em.persist(CommunityComment.create(post, parent, other, "답글", null));
            em.persist(CommunityComment.create(post, null, other, null, List.of("https://img/c")));
            return parent.getId();
        });
        assertThat(postService.getDetail(postId, authorId).commentCount()).isEqualTo(3);
        assertThat(feedService.getFeed(authorId, CommunityFeedTab.ALL, null, 20).items().get(0).post().commentCount())
                .isEqualTo(3);

        jdbcTemplate.update("update community_comment set deleted_at = current_timestamp where id = ?", parentId);

        assertThat(postService.getDetail(postId, authorId).commentCount()).isEqualTo(2);
    }

    // ---- 피드 ----

    @Test
    void 피드는_일반_글과_공개된_살까말까를_최신순으로_섞는다() {
        Long post1 = createPost(CommunityTopic.SAVING_TIP, "글1", "내용", List.of());
        clock.advance(Duration.ofMinutes(1));
        Long buy = createShouldIBuy(ShouldIBuyType.BUY_OR_NOT, true, List.of("https://img/p1"));
        clock.advance(Duration.ofMinutes(1));
        createShouldIBuy(ShouldIBuyType.BUY_OR_NOT, false, List.of());
        createShouldIBuy(ShouldIBuyType.BUY_OR_NOT, null, List.of());
        clock.advance(Duration.ofMinutes(1));
        Long post2 = createPost(CommunityTopic.QUESTION, "글2", "내용", List.of());
        clock.advance(Duration.ofMinutes(1));
        Long choice = createShouldIBuy(ShouldIBuyType.CHOICE, true, List.of());

        CommunityFeedResponse feed = feedService.getFeed(authorId, CommunityFeedTab.ALL, null, 20);

        assertThat(keys(feed.items())).containsExactly("SHOULD_I_BUY:" + choice, "POST:" + post2,
                "SHOULD_I_BUY:" + buy, "POST:" + post1);
        assertThat(feed.hasNext()).isFalse();
        assertThat(feed.nextCursor()).isNull();
        CommunityFeedItemResponse first = feed.items().get(0);
        assertThat(first.post()).isNull();
        assertThat(first.shouldIBuy().type()).isEqualTo(ShouldIBuyType.CHOICE);
        CommunityShouldIBuySummaryResponse buyItem = feed.items().get(2).shouldIBuy();
        assertThat(buyItem.thumbnailUrl()).isEqualTo("https://img/p1");
        assertThat(buyItem.status()).isEqualTo(ShouldIBuyState.OPEN);
        assertThat(buyItem.title()).isEqualTo("살까말까");
    }

    @Test
    void 피드_탭은_종류와_주제로_거른다() {
        Long saving = createPost(CommunityTopic.SAVING_TIP, "절약", "내용", List.of());
        Long question = createPost(CommunityTopic.QUESTION, "질문", "내용", List.of());
        Long buy = createShouldIBuy(ShouldIBuyType.BUY_OR_NOT, true, List.of());
        Long choice = createShouldIBuy(ShouldIBuyType.CHOICE, true, List.of());

        assertThat(keys(feedService.getFeed(authorId, CommunityFeedTab.SHOULD_I_BUY, null, 20).items()))
                .containsExactly("SHOULD_I_BUY:" + buy);
        assertThat(keys(feedService.getFeed(authorId, CommunityFeedTab.WHAT_TO_BUY, null, 20).items()))
                .containsExactly("SHOULD_I_BUY:" + choice);
        assertThat(keys(feedService.getFeed(authorId, CommunityFeedTab.SAVING_TIP, null, 20).items()))
                .containsExactly("POST:" + saving);
        assertThat(keys(feedService.getFeed(authorId, CommunityFeedTab.QUESTION, null, 20).items()))
                .containsExactly("POST:" + question);
        assertThat(feedService.getFeed(authorId, CommunityFeedTab.FREE, null, 20).items()).isEmpty();
        assertThat(feedService.getFeed(authorId, CommunityFeedTab.ALL, null, 20).items()).hasSize(4);
    }

    @Test
    void 피드_커서는_같은_시각의_글과_살까말까를_빠짐없이_한_번씩_넘긴다() {
        // 모두 같은 createdAt: 정렬은 POST(id 내림차순) → SHOULD_I_BUY(id 내림차순)
        List<String> expected = new ArrayList<>();
        List<Long> posts = new ArrayList<>();
        List<Long> buys = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            posts.add(createPost(CommunityTopic.FREE, "글" + i, "내용", List.of()));
            buys.add(createShouldIBuy(ShouldIBuyType.BUY_OR_NOT, true, List.of()));
        }
        posts.reversed().forEach(id -> expected.add("POST:" + id));
        buys.reversed().forEach(id -> expected.add("SHOULD_I_BUY:" + id));
        // 더 오래된 글 하나
        clock.advance(Duration.ofMinutes(-1));
        Long older = createPost(CommunityTopic.FREE, "옛날", "내용", List.of());
        expected.add("POST:" + older);

        List<String> seen = new ArrayList<>();
        String cursor = null;
        int pages = 0;
        do {
            CommunityFeedResponse page = feedService.getFeed(authorId, CommunityFeedTab.ALL, cursor, 3);
            seen.addAll(keys(page.items()));
            assertThat(page.hasNext()).isEqualTo(page.nextCursor() != null);
            cursor = page.nextCursor();
            pages++;
        } while (cursor != null);

        assertThat(seen).containsExactlyElementsOf(expected);
        assertThat(pages).isEqualTo(3);
    }

    @Test
    void 잘못된_커서와_size는_400() {
        assertError(() -> feedService.getFeed(authorId, CommunityFeedTab.ALL, "not-a-cursor", 20),
                CommunityErrorCode.INVALID_CURSOR);
        assertError(() -> feedService.getFeed(authorId, CommunityFeedTab.ALL, null, 0), CommonErrorCode.INVALID_INPUT_VALUE);
        assertError(() -> feedService.getFeed(authorId, CommunityFeedTab.ALL, null, 51), CommonErrorCode.INVALID_INPUT_VALUE);
    }

    @Test
    void 피드_항목은_미리보기_첫_사진_사진_수를_준다() {
        createPost(CommunityTopic.LEDGER_PROOF, "인증", "가".repeat(150), List.of("https://img/1", "https://img/2"));

        CommunityPostSummaryResponse item = feedService.getFeed(authorId, CommunityFeedTab.ALL, null, 20).items().get(0).post();

        assertThat(item.contentPreview()).isEqualTo("가".repeat(100));
        assertThat(item.thumbnailUrl()).isEqualTo("https://img/1");
        assertThat(item.imageCount()).isEqualTo(2);
        assertThat(item.topic()).isEqualTo(CommunityTopic.LEDGER_PROOF);
    }

    @Test
    void 피드_쿼리_수는_항목_수와_상관없다() {
        for (int i = 0; i < 2; i++) {
            Long postId = createPost(CommunityTopic.FREE, "글" + i, "내용", List.of("https://img/" + i));
            addComment(postId);
            createShouldIBuy(i % 2 == 0 ? ShouldIBuyType.BUY_OR_NOT : ShouldIBuyType.CHOICE, true,
                    List.of("https://img/p" + i));
        }
        long small = countQueries(() -> feedService.getFeed(authorId, CommunityFeedTab.ALL, null, 20));

        for (int i = 0; i < 8; i++) {
            Long postId = createPost(CommunityTopic.FREE, "더" + i, "내용", List.of("https://img/m" + i));
            addComment(postId);
            createShouldIBuy(i % 2 == 0 ? ShouldIBuyType.BUY_OR_NOT : ShouldIBuyType.CHOICE, true,
                    List.of("https://img/q" + i));
        }
        long large = countQueries(() -> assertThat(feedService.getFeed(authorId, CommunityFeedTab.ALL, null, 20).items())
                .hasSize(20));

        assertThat(large).isEqualTo(small).isLessThanOrEqualTo(6);
        long bookmarks = countQueries(() -> feedService.getMyPosts(authorId, null, 20));
        assertThat(bookmarks).isLessThanOrEqualTo(3);
    }

    // ---- 북마크 ----

    @Test
    void 북마크는_멱등이고_내_북마크는_북마크한_순서다() {
        Long first = createPost(CommunityTopic.FREE, "먼저 쓴 글", "내용", List.of());
        clock.advance(Duration.ofMinutes(1));
        Long second = createPost(CommunityTopic.FREE, "나중 쓴 글", "내용", List.of());

        postService.bookmark(second, otherId);
        clock.advance(Duration.ofMinutes(1));
        postService.bookmark(first, otherId);
        postService.bookmark(first, otherId);

        assertThat(bookmarkRepository.count()).isEqualTo(2);
        assertThat(postService.getDetail(first, otherId).isBookmarked()).isTrue();
        assertThat(postService.getDetail(first, authorId).isBookmarked()).isFalse();
        assertThat(ids(feedService.getMyBookmarks(otherId, null, 20))).containsExactly(first, second);

        CommunityPostListResponse page1 = feedService.getMyBookmarks(otherId, null, 1);
        assertThat(ids(page1)).containsExactly(first);
        assertThat(ids(feedService.getMyBookmarks(otherId, page1.nextCursor(), 1))).containsExactly(second);

        postService.unbookmark(first, otherId);
        postService.unbookmark(first, otherId);
        assertThat(postService.getDetail(first, otherId).isBookmarked()).isFalse();
        assertThat(ids(feedService.getMyBookmarks(otherId, null, 20))).containsExactly(second);
    }

    @Test
    void 동시에_북마크해도_한_번만_저장되고_모두_성공한다() throws Exception {
        Long postId = createPost(CommunityTopic.FREE, "제목", "내용", List.of());

        List<Throwable> failures = runConcurrently(6, () -> postService.bookmark(postId, otherId));

        assertThat(failures).isEmpty();
        assertThat(bookmarkRepository.count()).isEqualTo(1);
    }

    @Test
    void 없는_글은_북마크할_수_없다() {
        assertError(() -> postService.bookmark(999_999L, otherId), CommunityErrorCode.POST_NOT_FOUND);
    }

    // ---- 검색 · 내 글 ----

    @Test
    void 검색은_제목_내용에_포함된_일반_글만_찾는다() {
        Long inTitle = createPost(CommunityTopic.FREE, "Costco 장보기", "내용", List.of());
        clock.advance(Duration.ofMinutes(1));
        Long inContent = createPost(CommunityTopic.FREE, "후기", "이번 주 장보기 리스트", List.of());
        createPost(CommunityTopic.FREE, "다른 글", "상관없음", List.of());
        createShouldIBuy(ShouldIBuyType.BUY_OR_NOT, true, List.of());
        Long percent = createPost(CommunityTopic.FREE, "100% 환급", "내용", List.of());

        assertThat(ids(feedService.search(authorId, "장보기", null, 20))).containsExactly(inContent, inTitle);
        assertThat(ids(feedService.search(authorId, "  costco ", null, 20))).containsExactly(inTitle);
        assertThat(ids(feedService.search(authorId, "살까", null, 20))).isEmpty();
        assertThat(ids(feedService.search(authorId, "0%", null, 20))).containsExactly(percent);
        assertThat(ids(feedService.search(authorId, "_환", null, 20))).isEmpty();

        CommunityPostListResponse page1 = feedService.search(authorId, "장보기", null, 1);
        assertThat(page1.hasNext()).isTrue();
        assertThat(ids(feedService.search(authorId, "장보기", page1.nextCursor(), 1))).containsExactly(inTitle);
    }

    @Test
    void 검색어가_2자_미만이면_400() {
        for (String query : List.of("", " ", "장", " 장 ")) {
            assertError(() -> feedService.search(authorId, query, null, 20), CommonErrorCode.INVALID_INPUT_VALUE);
        }
    }

    @Test
    void 내가_쓴_글은_내_일반_글만_최신순() {
        Long mine1 = createPost(CommunityTopic.FREE, "내 글1", "내용", List.of());
        clock.advance(Duration.ofMinutes(1));
        Long mine2 = createPost(CommunityTopic.FREE, "내 글2", "내용", List.of());
        postService.create(otherId, request(CommunityTopic.FREE, "남의 글", "내용", List.of()));

        assertThat(ids(feedService.getMyPosts(authorId, null, 20))).containsExactly(mine2, mine1);
        CommunityPostListResponse page1 = feedService.getMyPosts(authorId, null, 1);
        assertThat(ids(page1)).containsExactly(mine2);
        assertThat(ids(feedService.getMyPosts(authorId, page1.nextCursor(), 1))).containsExactly(mine1);
    }

    // ---- 커뮤니티 닉네임 ----

    @Test
    void 커뮤니티_닉네임은_중복되면_409이고_내_닉네임은_다시_보내도_된다() {
        Long newbie = newMember("newbie", null);

        assertError(() -> memberService.updateCommunityProfile(newbie, "작성자"),
                MemberErrorCode.DUPLICATE_COMMUNITY_NICKNAME);
        assertThat(memberService.updateCommunityProfile(newbie, "새닉네임").communityNickname()).isEqualTo("새닉네임");
        assertThat(memberService.updateCommunityProfile(newbie, "새닉네임").communityNickname()).isEqualTo("새닉네임");
        assertThat(memberRepository.findById(newbie).orElseThrow().getCommunityNickname()).isEqualTo("새닉네임");

        postService.create(newbie, request(CommunityTopic.FREE, "이제 쓸 수 있다", "내용", List.of()));
    }

    // ---- 신고 엔티티 ----

    @Test
    void 같은_대상은_한_번만_신고할_수_있다() {
        tx.executeWithoutResult(status -> em.persist(Report.create(em.find(Member.class, otherId),
                ReportTargetType.SHOULD_I_BUY, 1L, ReportReason.AD)));
        tx.executeWithoutResult(status -> em.persist(Report.create(em.find(Member.class, otherId),
                ReportTargetType.COMMUNITY_POST, 1L, ReportReason.SPAM)));

        assertThatThrownBy(() -> tx.executeWithoutResult(status -> {
            em.persist(Report.create(em.find(Member.class, otherId), ReportTargetType.SHOULD_I_BUY, 1L,
                    ReportReason.ETC));
            em.flush();
        })).isInstanceOfAny(DataIntegrityViolationException.class, ConstraintViolationException.class);
        assertThat(count("report")).isEqualTo(2);
    }

    // ---- helpers ----

    private Long newMember(String providerId, String communityNickname) {
        Member member = Member.create(Provider.KAKAO, providerId, providerId, "https://img/profile-" + providerId);
        if (communityNickname != null) {
            member.updateCommunityNickname(communityNickname);
        }
        return memberRepository.save(member).getId();
    }

    private Long createPost(CommunityTopic topic, String title, String content, List<String> imageUrls) {
        return postService.create(authorId, request(topic, title, content, imageUrls)).id();
    }

    private static CommunityPostRequest request(CommunityTopic topic, String title, String content,
                                                List<String> imageUrls) {
        return new CommunityPostRequest(topic, title, content, imageUrls);
    }

    /** communityPublic 은 작성 API 연결 전이라 DB 에 직접 넣는다. */
    private Long createShouldIBuy(ShouldIBuyType type, Boolean communityPublic, List<String> firstImages) {
        Long id = tx.execute(status -> {
            ShouldIBuyPost post = ShouldIBuyPost.builder()
                    .author(em.find(Member.class, otherId))
                    .type(type)
                    .title("살까말까")
                    .closesAt(java.time.LocalDateTime.ofInstant(clock.instant(), SEOUL).plusDays(1))
                    .build();
            em.persist(post);
            // 첫 사진은 CHOICE 면 B 에만 둬서 "상품 순서대로 처음 나오는 사진"을 확인한다
            boolean choice = type == ShouldIBuyType.CHOICE;
            em.persist(ShouldIBuyProduct.create(post, "A", 1000, null, choice ? List.of() : firstImages, 0));
            if (choice) {
                em.persist(ShouldIBuyProduct.create(post, "B", 2000, null, firstImages, 1));
            }
            em.persist(ShouldIBuyComment.create(post, null, em.find(Member.class, authorId), "댓글",
                    CommentVisibility.ALL, null, null, null));
            return post.getId();
        });
        jdbcTemplate.update("update should_i_buy_post set community_public = ? where id = ?", communityPublic, id);
        return id;
    }

    private void addComment(Long postId) {
        tx.executeWithoutResult(status -> em.persist(CommunityComment.create(em.find(CommunityPost.class, postId),
                null, em.find(Member.class, otherId), "댓글", null)));
    }

    private static List<String> keys(List<CommunityFeedItemResponse> items) {
        return items.stream()
                .map(item -> item.type() + ":" + (item.type() == CommunityFeedItemType.POST
                        ? item.post().id() : item.shouldIBuy().id()))
                .toList();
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

    private List<Throwable> runConcurrently(int threads, Runnable task) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            futures.add(executor.submit((Callable<Void>) () -> {
                start.await();
                task.run();
                return null;
            }));
        }
        start.countDown();
        List<Throwable> failures = new ArrayList<>();
        for (Future<?> future : futures) {
            try {
                future.get(30, TimeUnit.SECONDS);
            } catch (java.util.concurrent.ExecutionException e) {
                failures.add(e.getCause());
            }
        }
        executor.shutdown();
        return failures;
    }

    private static void assertError(Runnable action, ErrorCode expected) {
        assertThatThrownBy(action::run).satisfies(e -> {
            assertThat(e).isInstanceOf(BusinessException.class);
            assertThat(((BusinessException) e).getErrorCode()).isEqualTo(expected);
        });
    }
}
