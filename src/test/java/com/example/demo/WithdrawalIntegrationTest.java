package com.example.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.dto.auth.LoginResponse;
import com.example.demo.dto.shouldibuy.VoteChoice;
import com.example.demo.dto.shouldibuy.VoteRequest;
import com.example.demo.entity.community.CommunityBookmark;
import com.example.demo.entity.community.CommunityComment;
import com.example.demo.entity.community.CommunityPost;
import com.example.demo.entity.community.CommunityTopic;
import com.example.demo.entity.feedback.Feedback;
import com.example.demo.entity.feedback.FeedbackType;
import com.example.demo.entity.group.ChatMessage;
import com.example.demo.entity.group.ChatMessageTransaction;
import com.example.demo.entity.group.GroupMember;
import com.example.demo.entity.group.GroupRoom;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.NotificationSetting;
import com.example.demo.entity.member.Provider;
import com.example.demo.entity.report.Report;
import com.example.demo.entity.report.ReportReason;
import com.example.demo.entity.report.ReportTargetType;
import com.example.demo.entity.shouldibuy.CommentVisibility;
import com.example.demo.entity.shouldibuy.ShouldIBuyComment;
import com.example.demo.entity.shouldibuy.ShouldIBuyPost;
import com.example.demo.entity.shouldibuy.ShouldIBuyProduct;
import com.example.demo.entity.shouldibuy.ShouldIBuyShare;
import com.example.demo.entity.shouldibuy.ShouldIBuyType;
import com.example.demo.entity.transaction.DailySummary;
import com.example.demo.entity.transaction.FavoriteTransaction;
import com.example.demo.entity.transaction.MonthlySummary;
import com.example.demo.entity.transaction.Transaction;
import com.example.demo.entity.transaction.TransactionCategory;
import com.example.demo.entity.transaction.TransactionShare;
import com.example.demo.entity.transaction.TransactionType;
import com.example.demo.entity.withdrawal.WithdrawalReason;
import com.example.demo.entity.withdrawal.WithdrawalReasonType;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.repository.withdrawal.WithdrawalReasonRepository;
import com.example.demo.service.auth.MemberAuthService;
import com.example.demo.service.auth.SocialProfile;
import com.example.demo.service.shouldibuy.ShouldIBuyService;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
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
 * 시큐리티 필터 체인 + 실제 DB 로 탈퇴 흐름을 검증한다. 테스트마다 롤백한다.
 * A 가 탈퇴하는 회원, B 는 같은 그룹의 다른 회원이다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class WithdrawalIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private MemberAuthService memberAuthService;
    @Autowired
    private MemberRepository memberRepository;
    @Autowired
    private WithdrawalReasonRepository withdrawalReasonRepository;
    @Autowired
    private ShouldIBuyService shouldIBuyService;
    @Autowired
    private EntityManager em;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private SocialProfile profileA;
    private LoginResponse loginA;
    private LoginResponse loginB;
    private Member a;
    private Member b;
    private GroupRoom group;

    private Long textMessageId;
    private Long transactionCardMessageId;
    private Long myPostCardMessageId;
    private Long myCommunityPostId;
    private Long bCommunityPostId;
    private Long myPostId;
    private Long bBuyOrNotPostId;
    private Long bChoicePostId;
    private Long choiceProductId;
    private Long myCommentOnBPostId;

    @BeforeEach
    void setUp() {
        long suffix = System.nanoTime();
        profileA = new SocialProfile(Provider.KAKAO, "withdraw-a-" + suffix, "탈퇴할사람", "https://cdn.example.com/a.png");
        loginA = memberAuthService.loginOrSignUp(profileA);
        loginB = memberAuthService.loginOrSignUp(new SocialProfile(Provider.APPLE, "withdraw-b-" + suffix, "남는사람", null));
        a = memberRepository.findByProviderAndProviderId(Provider.KAKAO, profileA.providerId()).orElseThrow();
        b = memberRepository.findByProviderAndProviderId(Provider.APPLE, "withdraw-b-" + suffix).orElseThrow();
        a.updateCommunityNickname("탈퇴" + (suffix % 100000));
        b.updateCommunityNickname("남음" + (suffix % 100000));

        group = persist(GroupRoom.create("절약방", null, "WD" + (suffix % 100) + "AB" + (suffix % 10000)));
        persist(GroupMember.create(group, a));
        persist(GroupMember.create(group, b));
        textMessageId = persist(ChatMessage.text(group, a, "안녕")).getId();

        // A 의 가계부 + 소비 공유 카드
        TransactionCategory category = persist(TransactionCategory.createCustom(a, "간식", "snack", TransactionType.EXPENSE, 99));
        Transaction transaction = persist(Transaction.create(a, category, "편의점", 3000, LocalDate.now()));
        ChatMessage transactionCard = persist(ChatMessage.shareTransactions(group, a, List.of(transaction)));
        persist(ChatMessageTransaction.create(transactionCard, transaction));
        persist(TransactionShare.create(transaction, group));
        transactionCardMessageId = transactionCard.getId();
        persist(FavoriteTransaction.create(a, category, "커피", 4500, 0, 0));
        persist(DailySummary.create(a, LocalDate.now()));
        persist(MonthlySummary.create(a, YearMonth.now()));
        persist(NotificationSetting.createDefault(a.getId()));

        // A 의 살까말까 (그룹 공유 + 채팅 카드) 에 B 가 투표 · 댓글
        ShouldIBuyPost myPost = persist(buyOrNot(a, "내 고민"));
        persist(ShouldIBuyProduct.create(myPost, "키보드", 100000, null, List.of(), 0));
        persist(ShouldIBuyShare.create(myPost, group));
        myPostCardMessageId = persist(ChatMessage.shareShouldIBuyPost(group, a, myPost)).getId();
        myPostId = myPost.getId();

        // B 의 살까말까 두 개에 A 가 투표 (사 / 선택지)
        ShouldIBuyPost bBuyOrNot = persist(buyOrNot(b, "B 고민"));
        persist(ShouldIBuyProduct.create(bBuyOrNot, "마우스", 50000, null, List.of(), 0));
        persist(ShouldIBuyShare.create(bBuyOrNot, group));
        bBuyOrNotPostId = bBuyOrNot.getId();
        ShouldIBuyPost bChoice = persist(ShouldIBuyPost.builder().author(b).type(ShouldIBuyType.CHOICE)
                .title("뭐 살까").closesAt(LocalDateTime.now().plusDays(1)).build());
        choiceProductId = persist(ShouldIBuyProduct.create(bChoice, "흰색", 10000, null, List.of(), 0)).getId();
        persist(ShouldIBuyProduct.create(bChoice, "검정", 10000, null, List.of(), 1));
        persist(ShouldIBuyShare.create(bChoice, group));
        bChoicePostId = bChoice.getId();
        em.flush();

        shouldIBuyService.vote(myPostId, b.getId(), new VoteRequest(VoteChoice.BUY, null));
        shouldIBuyService.vote(bBuyOrNotPostId, a.getId(), new VoteRequest(VoteChoice.BUY, null));
        shouldIBuyService.vote(bBuyOrNotPostId, memberWhoVotes(suffix).getId(), new VoteRequest(VoteChoice.NOT_BUY, null));
        shouldIBuyService.vote(bChoicePostId, a.getId(), new VoteRequest(VoteChoice.PRODUCT, choiceProductId));

        myPost = em.find(ShouldIBuyPost.class, myPostId);
        a = em.find(Member.class, a.getId());
        b = em.find(Member.class, b.getId());
        persist(ShouldIBuyComment.create(myPost, null, b, "사세요", CommentVisibility.ALL, null, null, null));
        myCommentOnBPostId = persist(ShouldIBuyComment.create(em.find(ShouldIBuyPost.class, bBuyOrNotPostId), null, a,
                "사지 마요", CommentVisibility.ALL, null, null, null)).getId();

        // 커뮤니티: A 의 글, B 글에 A 의 댓글 · 북마크, 신고 · 의견
        myCommunityPostId = persist(CommunityPost.create(a, CommunityTopic.SAVING_TIP, "A 의 팁", "아껴요", List.of())).getId();
        CommunityPost bPost = persist(CommunityPost.create(b, CommunityTopic.QUESTION, "B 의 질문", "어떻게?", List.of()));
        bCommunityPostId = bPost.getId();
        persist(CommunityComment.create(bPost, null, a, "이렇게요", List.of()));
        persist(CommunityBookmark.create(a, bPost));
        persist(Report.create(a, ReportTargetType.COMMUNITY_POST, bCommunityPostId, ReportReason.SPAM));
        persist(Feedback.create(a, FeedbackType.FEATURE, "좋아요"));
        em.flush();
        em.clear();
    }

    @Test
    void 탈퇴_안내_정보는_가계부_기록_수와_살까말까_수() throws Exception {
        mockMvc.perform(authA(get("/api/v1/members/me/withdrawal-summary")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.transactionCount").value(1))
                .andExpect(jsonPath("$.data.shouldIBuyCount").value(1));
    }

    @Test
    void 탈퇴하면_개인_데이터가_지워지고_남길_데이터는_남는다() throws Exception {
        withdrawA();

        Long id = a.getId();
        for (String table : List.of("transactions", "transaction_category", "favorite_transaction", "daily_summary",
                "monthly_summary", "refresh_token", "notification_setting", "community_bookmark", "group_member")) {
            assertThat(count("select count(*) from " + table + " where member_id = ?", id)).as(table).isZero();
        }
        assertThat(count("select count(*) from should_i_buy_post where author_id = ?", id)).isZero();
        assertThat(count("select count(*) from should_i_buy_vote where member_id = ?", id)).isZero();
        assertThat(count("select count(*) from should_i_buy_product where should_i_buy_post_id = ?", myPostId)).isZero();
        // 내 글에 달린 B 의 투표 · 댓글도 글과 함께 지워진다
        assertThat(count("select count(*) from should_i_buy_vote where should_i_buy_post_id = ?", myPostId)).isZero();
        assertThat(count("select count(*) from should_i_buy_comment where should_i_buy_post_id = ?", myPostId)).isZero();
        assertThat(count("select count(*) from should_i_buy_share where should_i_buy_post_id = ?", myPostId)).isZero();
        assertThat(count("select count(*) from transaction_share where group_id = ?", group.getId())).isZero();
        assertThat(count("select count(*) from chat_message_transaction where message_id = ?", transactionCardMessageId))
                .isZero();

        // 남는 것: 커뮤니티 글 · 댓글, 다른 사람 살까말까에 단 댓글, 채팅, 신고, 의견
        assertThat(count("select count(*) from community_post where author_id = ?", id)).isEqualTo(1);
        assertThat(count("select count(*) from community_comment where member_id = ?", id)).isEqualTo(1);
        assertThat(count("select count(*) from should_i_buy_comment where id = ?", myCommentOnBPostId)).isEqualTo(1);
        assertThat(count("select count(*) from chat_message where sender_id = ?", id)).isGreaterThanOrEqualTo(3);
        assertThat(count("select count(*) from report where reporter_id = ?", id)).isEqualTo(1);
        assertThat(count("select count(*) from feedback where member_id = ?", id)).isEqualTo(1);

        Member withdrawn = memberRepository.findById(id).orElseThrow();
        assertThat(withdrawn.isWithdrawn()).isTrue();
        assertThat(withdrawn.getNickname()).isEqualTo(Member.WITHDRAWN_NICKNAME);
        assertThat(withdrawn.getProfileImageUrl()).isNull();
        assertThat(withdrawn.getCommunityNickname()).isNull();
        assertThat(withdrawn.getProviderId()).isNotEqualTo(profileA.providerId());
    }

    @Test
    void 탈퇴하면_속한_그룹을_나가고_퇴장_메시지가_남는다() throws Exception {
        withdrawA();

        assertThat(count("select count(*) from group_member where group_id = ? and member_id = ?",
                group.getId(), a.getId())).isZero();
        assertThat(count("select count(*) from group_member where group_id = ? and member_id = ?",
                group.getId(), b.getId())).isEqualTo(1);
        assertThat(count("select count(*) from chat_message where group_id = ? and sender_id = ? and type = 'MEMBER_LEFT'",
                group.getId(), a.getId())).isEqualTo(1);
    }

    @Test
    void 커뮤니티_글_댓글_채팅_작성자는_탈퇴한_뭉치로_보인다() throws Exception {
        withdrawA();

        mockMvc.perform(authB(get("/api/v1/community/posts/" + myCommunityPostId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.author.communityNickname").value(Member.WITHDRAWN_NICKNAME))
                .andExpect(jsonPath("$.data.author.profileImageUrl").value(nullValue()));
        mockMvc.perform(authB(get("/api/v1/community/posts/" + bCommunityPostId + "/comments")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.comments[0].author.communityNickname").value(Member.WITHDRAWN_NICKNAME))
                .andExpect(jsonPath("$.data.comments[0].author.profileImageUrl").value(nullValue()));
        mockMvc.perform(authB(get("/api/v1/should-i-buys/" + bBuyOrNotPostId + "/comments")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.comments[?(@.id == " + myCommentOnBPostId + ")].author.nickname")
                        .value(contains(Member.WITHDRAWN_NICKNAME)));

        mockMvc.perform(authB(get("/api/v1/groups/" + group.getId() + "/messages")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.messages[?(@.id == " + textMessageId + ")].sender.nickname")
                        .value(contains(Member.WITHDRAWN_NICKNAME)))
                .andExpect(jsonPath("$.data.messages[?(@.id == " + textMessageId + ")].sender.profileImageUrl")
                        .value(contains(nullValue())))
                .andExpect(jsonPath("$.data.messages[?(@.id == " + textMessageId + ")].content").value(contains("안녕")))
                // 지워진 내역 · 살까말까를 담은 카드는 삭제된 카드로 보인다
                .andExpect(jsonPath("$.data.messages[?(@.id == " + transactionCardMessageId + ")].transactionCard.deleted")
                        .value(contains(true)))
                .andExpect(jsonPath("$.data.messages[?(@.id == " + myPostCardMessageId + ")].shouldIBuy.deleted")
                        .value(contains(true)));
    }

    @Test
    void 다른_사람_글에_한_내_투표가_사라지면_투표_수도_줄어든다() throws Exception {
        assertVoteCounts(bBuyOrNotPostId, 2, 1, 1);
        assertThat(count("select vote_count from should_i_buy_product where id = ?", choiceProductId)).isEqualTo(1);

        withdrawA();

        assertVoteCounts(bBuyOrNotPostId, 1, 0, 1);
        assertVoteCounts(bChoicePostId, 0, 0, 0);
        assertThat(count("select vote_count from should_i_buy_product where id = ?", choiceProductId)).isZero();
    }

    @Test
    void 같은_소셜_계정으로_다시_로그인하면_새_회원으로_가입된다() throws Exception {
        withdrawA();

        LoginResponse again = memberAuthService.loginOrSignUp(profileA);

        assertThat(again.isNewMember()).isTrue();
        Member rejoined = memberRepository.findByProviderAndProviderId(Provider.KAKAO, profileA.providerId())
                .orElseThrow();
        assertThat(rejoined.getId()).isNotEqualTo(a.getId());
        mockMvc.perform(get("/api/v1/members/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + again.accessToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.memberId").value(rejoined.getId()))
                .andExpect(jsonPath("$.data.communityNickname").value(nullValue()));
    }

    @Test
    void 탈퇴_후_기존_access_token_으로_요청하면_401() throws Exception {
        withdrawA();

        mockMvc.perform(authA(get("/api/v1/members/me")))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(authA(delete("/api/v1/members/me")))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(authB(get("/api/v1/members/me")))
                .andExpect(status().isOk());
    }

    @Test
    void 탈퇴_사유는_회원과_연결_없이_저장된다() throws Exception {
        long before = withdrawalReasonRepository.count();

        withdrawA();

        List<WithdrawalReason> reasons = withdrawalReasonRepository.findAll();
        assertThat(reasons).hasSize((int) before + 1);
        WithdrawalReason saved = reasons.stream().max((x, y) -> Long.compare(x.getId(), y.getId())).orElseThrow();
        assertThat(saved.reasonTypes()).containsExactly(WithdrawalReasonType.TOO_TEDIOUS, WithdrawalReasonType.ETC);
        assertThat(saved.getContent()).isEqualTo("잘 썼어요");
        assertThat(saved.getCreatedAt()).isNotNull();
    }

    @Test
    void 본문_없이도_탈퇴할_수_있다() throws Exception {
        mockMvc.perform(authA(delete("/api/v1/members/me")))
                .andExpect(status().isOk());
        em.flush();
        em.clear();

        assertThat(memberRepository.findById(a.getId()).orElseThrow().isWithdrawn()).isTrue();
    }

    private void withdrawA() throws Exception {
        mockMvc.perform(authA(delete("/api/v1/members/me"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reasons\":[\"ETC\",\"TOO_TEDIOUS\"],\"content\":\"잘 썼어요\"}"))
                .andExpect(status().isOk());
        // 테스트 트랜잭션은 커밋하지 않으므로 직접 flush 한다 (운영에서는 커밋 시 반영)
        em.flush();
        em.clear();
    }

    private void assertVoteCounts(Long postId, int total, int buy, int notBuy) {
        assertThat(jdbcTemplate.queryForMap(
                "select vote_count, buy_count, not_buy_count from should_i_buy_post where id = ?", postId).values())
                .map(value -> ((Number) value).intValue())
                .containsExactly(total, buy, notBuy);
    }

    private Member memberWhoVotes(long suffix) {
        Member c = persist(Member.create(Provider.KAKAO, "withdraw-c-" + suffix, "투표만", null));
        persist(GroupMember.create(group, c));
        em.flush();
        return c;
    }

    private static ShouldIBuyPost buyOrNot(Member author, String title) {
        return ShouldIBuyPost.builder().author(author).type(ShouldIBuyType.BUY_OR_NOT).title(title)
                .closesAt(LocalDateTime.now().plusDays(1)).build();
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
}
