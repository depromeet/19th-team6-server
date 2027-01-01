package com.example.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.dto.auth.LoginResponse;
import com.example.demo.entity.community.CommunityBookmark;
import com.example.demo.entity.community.CommunityComment;
import com.example.demo.entity.community.CommunityPost;
import com.example.demo.entity.community.CommunityTopic;
import com.example.demo.entity.group.GroupMember;
import com.example.demo.entity.group.GroupRoom;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.MemberBlock;
import com.example.demo.entity.member.Provider;
import com.example.demo.entity.shouldibuy.CommentVisibility;
import com.example.demo.entity.shouldibuy.ShouldIBuyComment;
import com.example.demo.entity.shouldibuy.ShouldIBuyPost;
import com.example.demo.entity.shouldibuy.ShouldIBuyProduct;
import com.example.demo.entity.shouldibuy.ShouldIBuyShare;
import com.example.demo.entity.shouldibuy.ShouldIBuyType;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.service.auth.MemberAuthService;
import com.example.demo.service.auth.SocialProfile;
import com.example.demo.service.community.CommunityCommentService;
import com.example.demo.service.community.CommunityFeedService;
import com.example.demo.dto.community.CommunityFeedTab;
import com.example.demo.service.shouldibuy.ShouldIBuyCommentService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import java.time.LocalDateTime;
import java.util.List;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/**
 * 시큐리티 필터 체인 + 실제 DB 로 커뮤니티 차단의 노출 범위를 검증한다. 테스트마다 롤백한다.
 * A 가 B 를 차단하고, C 는 제3자다. 차단 행은 테스트 트랜잭션 안에서 직접 만든다
 * (차단 API 는 트랜잭션 밖에서 저장해서 롤백되는 테스트 데이터를 못 본다 → BlockServiceJpaTest).
 */
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureMockMvc
@Transactional
class BlockIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private MemberAuthService memberAuthService;
    @Autowired
    private MemberRepository memberRepository;
    @Autowired
    private CommunityCommentService communityCommentService;
    @Autowired
    private CommunityFeedService communityFeedService;
    @Autowired
    private ShouldIBuyCommentService shouldIBuyCommentService;
    @Autowired
    private EntityManager em;
    @Autowired
    private EntityManagerFactory entityManagerFactory;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private long suffix;
    private String keyword;
    private LoginResponse loginA;
    private LoginResponse loginB;
    private LoginResponse loginC;
    private Member a;
    private Member b;
    private Member c;

    private Long bPostId;
    private Long cPostId;
    private Long bLoneCommentId;
    private Long bRepliedCommentId;
    private Long cReplyOnBCommentId;
    private Long cTopCommentId;
    private Long bReplyOnCCommentId;
    private Long shouldIBuyId;
    private Long bShouldIBuyCommentId;
    private Long cReplyOnBShouldIBuyCommentId;

    @BeforeEach
    void setUp() {
        suffix = System.nanoTime();
        keyword = "차단검색" + (suffix % 100000);
        loginA = signUp("block-a-");
        loginB = signUp("block-b-");
        loginC = signUp("block-c-");
        a = member("block-a-");
        b = member("block-b-");
        c = member("block-c-");
        a.updateCommunityNickname("에이" + (suffix % 100000));
        b.updateCommunityNickname("비" + (suffix % 100000));
        c.updateCommunityNickname("씨" + (suffix % 100000));

        CommunityPost bPost = persist(CommunityPost.create(b, CommunityTopic.FREE, keyword + " B 글", "내용", List.of()));
        bPostId = bPost.getId();
        CommunityPost cPost = persist(CommunityPost.create(c, CommunityTopic.FREE, keyword + " C 글", "내용", List.of()));
        cPostId = cPost.getId();
        persist(CommunityBookmark.create(a, bPost));
        persist(CommunityBookmark.create(a, cPost));
        persist(CommunityComment.create(bPost, null, a, "A 가 B 글에 단 댓글", List.of()));

        // C 의 글: B 의 답글 없는 댓글 / B 의 댓글 + C 의 답글 / C 의 댓글 + B 의 답글
        bLoneCommentId = persist(CommunityComment.create(cPost, null, b, "B 혼자", List.of())).getId();
        CommunityComment bReplied = persist(CommunityComment.create(cPost, null, b, "B 답글 받음", List.of()));
        bRepliedCommentId = bReplied.getId();
        cReplyOnBCommentId = persist(CommunityComment.create(cPost, bReplied, c, "C 의 답글", List.of())).getId();
        CommunityComment cTop = persist(CommunityComment.create(cPost, null, c, "C 의 댓글", List.of()));
        cTopCommentId = cTop.getId();
        bReplyOnCCommentId = persist(CommunityComment.create(cPost, cTop, b, "B 의 답글", List.of())).getId();

        // B 의 커뮤니티 공개 살까말까: B 의 댓글 + C 의 답글
        ShouldIBuyPost shouldIBuy = persist(ShouldIBuyPost.builder().author(b).type(ShouldIBuyType.BUY_OR_NOT)
                .title(keyword + " 살까").closesAt(LocalDateTime.now().plusDays(1)).build());
        persist(ShouldIBuyProduct.create(shouldIBuy, "키보드", 10000, null, List.of(), 0));
        shouldIBuyId = shouldIBuy.getId();
        ShouldIBuyComment bComment = persist(ShouldIBuyComment.create(shouldIBuy, null, b, "B 살까 댓글",
                CommentVisibility.ALL, null, null, null));
        bShouldIBuyCommentId = bComment.getId();
        cReplyOnBShouldIBuyCommentId = persist(ShouldIBuyComment.create(shouldIBuy, bComment, c, "C 살까 답글",
                CommentVisibility.ALL, null, null, null)).getId();
        em.flush();
        jdbcTemplate.update("update should_i_buy_post set community_public = true where id = ?", shouldIBuyId);
        em.clear();
    }

    @Test
    void 차단하면_차단한_사람의_글이_피드_검색_북마크_댓글단글에서_빠지고_상세는_404() throws Exception {
        blockBByA();

        mockMvc.perform(authA(get("/api/v1/community/feed").param("size", "50")))
                .andExpect(status().isOk())
                .andExpect(jsonPath(feedPost(bPostId), empty()))
                .andExpect(jsonPath(feedPost(cPostId), hasSize(1)))
                .andExpect(jsonPath(feedShouldIBuy(shouldIBuyId), empty()));
        mockMvc.perform(authA(get("/api/v1/community/search").param("q", keyword)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[*].id").value(contains(cPostId.intValue())));
        mockMvc.perform(authA(get("/api/v1/members/me/community/bookmarks")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[*].id").value(contains(cPostId.intValue())));
        mockMvc.perform(authA(get("/api/v1/members/me/community/commented-posts")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items", empty()));
        mockMvc.perform(authA(get("/api/v1/community/posts/" + bPostId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("P001"));
        mockMvc.perform(authA(get("/api/v1/community/posts/" + bPostId + "/comments")))
                .andExpect(status().isNotFound());
        mockMvc.perform(authA(get("/api/v1/should-i-buys/" + shouldIBuyId)))
                .andExpect(status().isNotFound());
    }

    @Test
    void 차단은_한쪽_방향이라_차단당한_사람과_제3자에게는_그대로_보인다() throws Exception {
        CommunityPost aPost = persist(CommunityPost.create(em.find(Member.class, a.getId()), CommunityTopic.FREE,
                keyword + " A 글", "내용", List.of()));
        blockBByA();

        // B 는 A 의 글을 그대로 본다
        mockMvc.perform(authB(get("/api/v1/community/feed").param("size", "50")))
                .andExpect(jsonPath(feedPost(aPost.getId()), hasSize(1)));
        mockMvc.perform(authB(get("/api/v1/community/posts/" + aPost.getId())))
                .andExpect(status().isOk());
        // C 는 B 의 글 · 댓글을 그대로 본다
        mockMvc.perform(authC(get("/api/v1/community/feed").param("size", "50")))
                .andExpect(jsonPath(feedPost(bPostId), hasSize(1)))
                .andExpect(jsonPath(feedShouldIBuy(shouldIBuyId), hasSize(1)));
        mockMvc.perform(authC(get("/api/v1/community/posts/" + bPostId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.author.memberId").value(b.getId()));
        mockMvc.perform(authC(get("/api/v1/community/posts/" + cPostId + "/comments")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.commentCount").value(5))
                .andExpect(jsonPath("$.data.comments", hasSize(3)))
                .andExpect(jsonPath("$.data.comments[0].author.memberId").value(b.getId()))
                .andExpect(jsonPath("$.data.comments[*].blocked").value(contains(false, false, false)));
    }

    @Test
    void 차단한_사람의_댓글은_답글이_있으면_자리표시_없으면_빠지고_답글도_빠진다() throws Exception {
        blockBByA();

        mockMvc.perform(authA(get("/api/v1/community/posts/" + cPostId + "/comments")))
                .andExpect(status().isOk())
                // C 의 답글 + C 의 댓글만 센다
                .andExpect(jsonPath("$.data.commentCount").value(2))
                .andExpect(jsonPath("$.data.comments", hasSize(2)))
                .andExpect(jsonPath("$.data.comments[0].id").value(bRepliedCommentId))
                .andExpect(jsonPath("$.data.comments[0].blocked").value(true))
                .andExpect(jsonPath("$.data.comments[0].author").value(nullValue()))
                .andExpect(jsonPath("$.data.comments[0].content").value(nullValue()))
                .andExpect(jsonPath("$.data.comments[0].imageUrls", empty()))
                .andExpect(jsonPath("$.data.comments[0].replies[*].id").value(contains(cReplyOnBCommentId.intValue())))
                .andExpect(jsonPath("$.data.comments[1].id").value(cTopCommentId))
                .andExpect(jsonPath("$.data.comments[1].blocked").value(false))
                .andExpect(jsonPath("$.data.comments[1].replies", empty()));
        // 피드 · 상세의 댓글 수도 A 기준
        mockMvc.perform(authA(get("/api/v1/community/posts/" + cPostId)))
                .andExpect(jsonPath("$.data.commentCount").value(2));
        mockMvc.perform(authA(get("/api/v1/community/feed").param("size", "50")))
                .andExpect(jsonPath(feedPost(cPostId) + ".commentCount").value(contains(2)));
        mockMvc.perform(authA(get("/api/v1/community/posts/" + cPostId + "/comments")))
                .andExpect(jsonPath("$.data.comments..id", not(hasItem(bLoneCommentId.intValue()))))
                .andExpect(jsonPath("$.data.comments..id", not(hasItem(bReplyOnCCommentId.intValue()))));
    }

    @Test
    void 커뮤니티_공개_살까말까의_차단한_사람_댓글도_자리표시로_남는다() throws Exception {
        ShouldIBuyPost cShouldIBuy = persist(ShouldIBuyPost.builder().author(em.find(Member.class, c.getId()))
                .type(ShouldIBuyType.BUY_OR_NOT).title("C 살까").closesAt(LocalDateTime.now().plusDays(1)).build());
        persist(ShouldIBuyProduct.create(cShouldIBuy, "마우스", 10000, null, List.of(), 0));
        ShouldIBuyComment bOnC = persist(ShouldIBuyComment.create(cShouldIBuy, null, em.find(Member.class, b.getId()),
                "B 댓글", CommentVisibility.ALL, null, null, null));
        persist(ShouldIBuyComment.create(cShouldIBuy, bOnC, em.find(Member.class, c.getId()), "C 답글",
                CommentVisibility.ALL, null, null, null));
        persist(ShouldIBuyComment.create(cShouldIBuy, null, em.find(Member.class, b.getId()), "B 혼자",
                CommentVisibility.ALL, null, null, null));
        em.flush();
        jdbcTemplate.update("update should_i_buy_post set community_public = true where id = ?", cShouldIBuy.getId());
        blockBByA();

        mockMvc.perform(authA(get("/api/v1/should-i-buys/" + cShouldIBuy.getId() + "/comments")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.commentCount").value(1))
                .andExpect(jsonPath("$.data.comments", hasSize(1)))
                .andExpect(jsonPath("$.data.comments[0].id").value(bOnC.getId()))
                .andExpect(jsonPath("$.data.comments[0].blocked").value(true))
                .andExpect(jsonPath("$.data.comments[0].author").value(nullValue()))
                .andExpect(jsonPath("$.data.comments[0].content").value(nullValue()))
                .andExpect(jsonPath("$.data.comments[0].replies[0].content").value("C 답글"));
        mockMvc.perform(authA(get("/api/v1/community/feed").param("size", "50")))
                .andExpect(jsonPath(feedShouldIBuy(cShouldIBuy.getId()) + ".commentCount").value(contains(1)));
    }

    @Test
    void 같은_그룹_멤버로_볼_때는_차단과_상관없이_그대로_보인다() throws Exception {
        GroupRoom group = persist(GroupRoom.create("차단방", null, "BK" + (suffix % 1000000)));
        persist(GroupMember.create(group, em.find(Member.class, a.getId())));
        persist(GroupMember.create(group, em.find(Member.class, b.getId())));
        persist(GroupMember.create(group, em.find(Member.class, c.getId())));
        persist(ShouldIBuyShare.create(em.find(ShouldIBuyPost.class, shouldIBuyId), group));
        blockBByA();

        mockMvc.perform(authA(get("/api/v1/should-i-buys/" + shouldIBuyId)))
                .andExpect(status().isOk());
        mockMvc.perform(authA(get("/api/v1/should-i-buys/" + shouldIBuyId + "/comments")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.commentCount").value(2))
                .andExpect(jsonPath("$.data.comments[0].id").value(bShouldIBuyCommentId))
                .andExpect(jsonPath("$.data.comments[0].blocked").value(false))
                .andExpect(jsonPath("$.data.comments[0].content").value("B 살까 댓글"))
                .andExpect(jsonPath("$.data.comments[0].replies[0].id").value(cReplyOnBShouldIBuyCommentId));
        mockMvc.perform(authA(get("/api/v1/groups/" + group.getId() + "/should-i-buys")))
                .andExpect(status().isOk());
    }

    @Test
    void 차단을_해제하면_다시_보인다() throws Exception {
        blockBByA();
        mockMvc.perform(authA(get("/api/v1/community/posts/" + bPostId)))
                .andExpect(status().isNotFound());

        mockMvc.perform(authA(delete("/api/v1/blocks/" + b.getId())))
                .andExpect(status().isOk());
        em.flush();
        em.clear();

        mockMvc.perform(authA(get("/api/v1/community/posts/" + bPostId)))
                .andExpect(status().isOk());
        mockMvc.perform(authA(get("/api/v1/community/feed").param("size", "50")))
                .andExpect(jsonPath(feedPost(bPostId), hasSize(1)))
                .andExpect(jsonPath(feedShouldIBuy(shouldIBuyId), hasSize(1)));
        mockMvc.perform(authA(get("/api/v1/community/posts/" + cPostId + "/comments")))
                .andExpect(jsonPath("$.data.commentCount").value(5))
                .andExpect(jsonPath("$.data.comments", hasSize(3)));
        mockMvc.perform(authA(get("/api/v1/blocks")))
                .andExpect(jsonPath("$.data", empty()));
        // 차단하지 않은 사람을 해제해도 200
        mockMvc.perform(authA(delete("/api/v1/blocks/" + c.getId())))
                .andExpect(status().isOk());
    }

    @Test
    void 차단_목록은_최근_차단_순이고_커뮤니티_닉네임과_사진을_준다() throws Exception {
        persist(MemberBlock.create(em.find(Member.class, a.getId()), em.find(Member.class, b.getId())));
        em.flush();
        persist(MemberBlock.create(em.find(Member.class, a.getId()), em.find(Member.class, c.getId())));
        em.flush();
        jdbcTemplate.update("update member_block set created_at = ? where blocked_id = ?",
                LocalDateTime.of(2026, 12, 1, 9, 0), b.getId());
        jdbcTemplate.update("update member_block set created_at = ? where blocked_id = ?",
                LocalDateTime.of(2026, 12, 2, 9, 0), c.getId());
        em.clear();

        mockMvc.perform(authA(get("/api/v1/blocks")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[*].memberId").value(contains(c.getId().intValue(), b.getId().intValue())))
                .andExpect(jsonPath("$.data[0].communityNickname").value("씨" + (suffix % 100000)))
                .andExpect(jsonPath("$.data[0].profileImageUrl").value(nullValue()))
                .andExpect(jsonPath("$.data[0].blockedAt").value("2026-12-02T09:00:00+09:00"));
        // 차단당한 B 의 목록에는 없다
        mockMvc.perform(authB(get("/api/v1/blocks")))
                .andExpect(jsonPath("$.data", empty()));
    }

    @Test
    void 자기_자신은_차단할_수_없고_없는_회원은_404() throws Exception {
        mockMvc.perform(authA(post("/api/v1/blocks")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"memberId\":" + a.getId() + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("M004"));
        mockMvc.perform(authA(post("/api/v1/blocks")).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"memberId\":" + Long.MAX_VALUE + "}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("M001"));
        mockMvc.perform(authA(post("/api/v1/blocks")).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("C001"));
    }

    @Test
    void 탈퇴하면_내가_한_차단과_당한_차단이_모두_지워진다() throws Exception {
        blockBByA();
        persist(MemberBlock.create(em.find(Member.class, c.getId()), em.find(Member.class, a.getId())));
        persist(MemberBlock.create(em.find(Member.class, c.getId()), em.find(Member.class, b.getId())));
        em.flush();

        mockMvc.perform(authA(delete("/api/v1/members/me")).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isOk());
        em.flush();
        em.clear();

        assertThat(count("select count(*) from member_block where blocker_id = ? or blocked_id = ?",
                a.getId(), a.getId())).isZero();
        assertThat(count("select count(*) from member_block where blocker_id = ? and blocked_id = ?",
                c.getId(), b.getId())).isEqualTo(1);
    }

    @Test
    void 차단한_사람이_많아도_댓글_목록과_피드의_쿼리_수는_같다() {
        // C 의 커뮤니티 공개 살까말까에 B 가 댓글
        ShouldIBuyPost cShouldIBuy = persist(ShouldIBuyPost.builder().author(em.find(Member.class, c.getId()))
                .type(ShouldIBuyType.BUY_OR_NOT).title("C 살까").closesAt(LocalDateTime.now().plusDays(1)).build());
        persist(ShouldIBuyProduct.create(cShouldIBuy, "마우스", 10000, null, List.of(), 0));
        persist(ShouldIBuyComment.create(cShouldIBuy, null, em.find(Member.class, b.getId()), "B 댓글",
                CommentVisibility.ALL, null, null, null));
        em.flush();
        Long cShouldIBuyId = cShouldIBuy.getId();
        jdbcTemplate.update("update should_i_buy_post set community_public = true where id = ?", cShouldIBuyId);
        blockBByA();
        long commentsBefore = statementsOf(() -> communityCommentService.getComments(cPostId, a.getId()));
        long shouldIBuyCommentsBefore = statementsOf(
                () -> shouldIBuyCommentService.getComments(cShouldIBuyId, a.getId()));
        long feedBefore = statementsOf(() -> communityFeedService.getFeed(a.getId(), CommunityFeedTab.ALL, null, 20));

        // 차단한 사람 5명이 각자 댓글 + 답글 · 글을 더 쓴다
        CommunityPost cPost = em.find(CommunityPost.class, cPostId);
        Member blocker = em.find(Member.class, a.getId());
        Member cMember = em.find(Member.class, c.getId());
        for (int i = 0; i < 5; i++) {
            Member other = persist(Member.create(Provider.KAKAO, "block-x" + i + "-" + suffix, "다른" + i, null));
            persist(MemberBlock.create(blocker, other));
            CommunityComment comment = persist(CommunityComment.create(cPost, null, other, "댓글" + i, List.of()));
            persist(CommunityComment.create(cPost, comment, cMember, "답글" + i, List.of()));
            persist(CommunityPost.create(other, CommunityTopic.FREE, "글" + i, "내용", List.of()));
            ShouldIBuyComment shouldIBuyComment = persist(ShouldIBuyComment.create(
                    em.find(ShouldIBuyPost.class, cShouldIBuyId), null, other, "살까 댓글" + i, CommentVisibility.ALL,
                    null, null, null));
            persist(ShouldIBuyComment.create(em.find(ShouldIBuyPost.class, cShouldIBuyId), shouldIBuyComment, cMember,
                    "살까 답글" + i, CommentVisibility.ALL, null, null, null));
        }
        em.flush();
        em.clear();

        assertThat(statementsOf(() -> communityCommentService.getComments(cPostId, a.getId())))
                .isEqualTo(commentsBefore);
        assertThat(statementsOf(() -> shouldIBuyCommentService.getComments(cShouldIBuyId, a.getId())))
                .isEqualTo(shouldIBuyCommentsBefore);
        assertThat(statementsOf(() -> communityFeedService.getFeed(a.getId(), CommunityFeedTab.ALL, null, 20)))
                .isEqualTo(feedBefore);
    }

    private void blockBByA() {
        persist(MemberBlock.create(em.find(Member.class, a.getId()), em.find(Member.class, b.getId())));
        em.flush();
        em.clear();
    }

    private long statementsOf(Runnable action) {
        em.flush();
        em.clear();
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.clear();
        action.run();
        return statistics.getPrepareStatementCount();
    }

    private static String feedPost(Long postId) {
        return "$.data.items[?(@.post.id == " + postId + ")].post";
    }

    private static String feedShouldIBuy(Long postId) {
        return "$.data.items[?(@.shouldIBuy.id == " + postId + ")].shouldIBuy";
    }

    private LoginResponse signUp(String prefix) {
        return memberAuthService.loginOrSignUp(new SocialProfile(Provider.KAKAO, prefix + suffix, "닉", null));
    }

    private Member member(String prefix) {
        return memberRepository.findByProviderAndProviderId(Provider.KAKAO, prefix + suffix).orElseThrow();
    }

    private long count(String sql, Object... args) {
        Long value = jdbcTemplate.queryForObject(sql, Long.class, args);
        return value == null ? 0 : value;
    }

    private <T> T persist(T entity) {
        em.persist(entity);
        return entity;
    }

    private MockHttpServletRequestBuilder authA(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + loginA.accessToken());
    }

    private MockHttpServletRequestBuilder authB(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + loginB.accessToken());
    }

    private MockHttpServletRequestBuilder authC(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + loginC.accessToken());
    }
}
