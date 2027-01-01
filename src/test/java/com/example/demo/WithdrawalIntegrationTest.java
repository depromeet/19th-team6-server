package com.example.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import com.example.demo.entity.member.TermsAgreement;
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
import java.time.ZoneId;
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
    private Long imageMessageId;
    private Long recapMessageId;
    private Long bTextMessageId;
    private Long transactionCardMessageId;
    private Long myPostCardMessageId;
    private Long myCommunityPostId;
    private Long bCommunityPostId;
    private Long myPostId;
    private Long bBuyOrNotPostId;
    private Long bChoicePostId;
    private Long choiceProductId;
    private Long myCommentOnBPostId;
    private Long myRepliedCommentOnBPostId;
    private Long bReplyOnMyShouldIBuyCommentId;
    private Long bCommentOnMyCommunityPostId;
    private Long myLoneCommunityCommentId;
    private Long myRepliedCommunityCommentId;
    private Long bReplyOnMyCommunityCommentId;
    private Long bCommunityCommentId;
    private Long myReplyOnBCommunityCommentId;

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
        imageMessageId = persist(ChatMessage.image(group, a, "https://cdn.example.com/chat/1/x.png")).getId();
        recapMessageId = persist(ChatMessage.shareMonthlyRecap(group, a, YearMonth.of(2026, 11), 52000L)).getId();
        bTextMessageId = persist(ChatMessage.text(group, b, "남는 말")).getId();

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
        ShouldIBuyPost bPostForComments = em.find(ShouldIBuyPost.class, bBuyOrNotPostId);
        myCommentOnBPostId = persist(ShouldIBuyComment.create(bPostForComments, null, a,
                "사지 마요", CommentVisibility.ALL, null, null, List.of("https://cdn.example.com/comment/1/c.png"))).getId();
        ShouldIBuyComment myRepliedComment = persist(ShouldIBuyComment.create(bPostForComments, null, a,
                "답글 받을 댓글", CommentVisibility.ALL, null, null, null));
        myRepliedCommentOnBPostId = myRepliedComment.getId();
        bReplyOnMyShouldIBuyCommentId = persist(ShouldIBuyComment.create(bPostForComments, myRepliedComment, b,
                "B 의 답글", CommentVisibility.ALL, null, null, null)).getId();

        // 커뮤니티: A 의 글, B 글에 A 의 댓글 · 북마크, 신고 · 의견
        CommunityPost myCommunityPost = persist(CommunityPost.create(a, CommunityTopic.SAVING_TIP, "A 의 팁", "아껴요",
                List.of("https://cdn.example.com/community/1/p.png")));
        myCommunityPostId = myCommunityPost.getId();
        CommunityComment bCommentOnMine = persist(CommunityComment.create(myCommunityPost, null, b, "좋은 팁", List.of()));
        bCommentOnMyCommunityPostId = bCommentOnMine.getId();
        persist(CommunityComment.create(myCommunityPost, bCommentOnMine, a, "고마워요", List.of()));
        persist(CommunityBookmark.create(b, myCommunityPost));

        CommunityPost bPost = persist(CommunityPost.create(b, CommunityTopic.QUESTION, "B 의 질문", "어떻게?", List.of()));
        bCommunityPostId = bPost.getId();
        myLoneCommunityCommentId = persist(CommunityComment.create(bPost, null, a, "이렇게요",
                List.of("https://cdn.example.com/community/1/c.png"))).getId();
        CommunityComment myReplied = persist(CommunityComment.create(bPost, null, a, "답글 받을 댓글", List.of()));
        myRepliedCommunityCommentId = myReplied.getId();
        bReplyOnMyCommunityCommentId = persist(CommunityComment.create(bPost, myReplied, b, "B 의 답글", List.of()))
                .getId();
        CommunityComment bComment = persist(CommunityComment.create(bPost, null, b, "B 의 댓글", List.of()));
        bCommunityCommentId = bComment.getId();
        myReplyOnBCommunityCommentId = persist(CommunityComment.create(bPost, bComment, a, "A 의 답글", List.of()))
                .getId();
        persist(CommunityBookmark.create(a, bPost));
        persist(Report.create(a, ReportTargetType.COMMUNITY_POST, bCommunityPostId, ReportReason.SPAM));
        persist(Report.create(b, ReportTargetType.COMMUNITY_POST, myCommunityPostId, ReportReason.SPAM));
        persist(Feedback.create(a, FeedbackType.FEATURE, "좋아요"));
        persist(TermsAgreement.agree(a.getId(), true, LocalDateTime.now()));
        persist(TermsAgreement.agree(b.getId(), false, LocalDateTime.now()));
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
        // 다른 사람 글에 한 내 투표는 남는다 (투표자는 익명화된 회원 행)
        assertThat(count("select count(*) from should_i_buy_vote where member_id = ?", id)).isEqualTo(2);
        assertThat(count("select count(*) from should_i_buy_product where should_i_buy_post_id = ?", myPostId)).isZero();
        // 내 글에 달린 B 의 투표 · 댓글도 글과 함께 지워진다
        assertThat(count("select count(*) from should_i_buy_vote where should_i_buy_post_id = ?", myPostId)).isZero();
        assertThat(count("select count(*) from should_i_buy_comment where should_i_buy_post_id = ?", myPostId)).isZero();
        assertThat(count("select count(*) from should_i_buy_share where should_i_buy_post_id = ?", myPostId)).isZero();
        assertThat(count("select count(*) from transaction_share where group_id = ?", group.getId())).isZero();
        assertThat(count("select count(*) from chat_message_transaction where message_id = ?", transactionCardMessageId))
                .isZero();

        // 내가 한 신고 · 약관 동의도 지워진다 (남이 한 신고 · 약관 동의, 내 의견은 남는다)
        assertThat(count("select count(*) from report where reporter_id = ?", id)).isZero();
        assertThat(count("select count(*) from report where reporter_id = ?", b.getId())).isEqualTo(1);
        assertThat(count("select count(*) from terms_agreement where member_id = ?", id)).isZero();
        assertThat(count("select count(*) from terms_agreement where member_id = ?", b.getId())).isEqualTo(1);
        assertThat(count("select count(*) from feedback where member_id = ?", id)).isEqualTo(1);
        // 채팅 메시지는 남는다
        assertThat(count("select count(*) from chat_message where sender_id = ?", id)).isGreaterThanOrEqualTo(5);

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
    void 내_커뮤니티_글은_달린_댓글_사진_북마크와_함께_지워진다() throws Exception {
        withdrawA();

        assertThat(count("select count(*) from community_post where author_id = ?", a.getId())).isZero();
        assertThat(count("select count(*) from community_post_image where post_id = ?", myCommunityPostId)).isZero();
        assertThat(count("select count(*) from community_comment where post_id = ?", myCommunityPostId)).isZero();
        assertThat(count("select count(*) from community_comment where id = ?", bCommentOnMyCommunityPostId)).isZero();
        assertThat(count("select count(*) from community_bookmark where post_id = ?", myCommunityPostId)).isZero();
        mockMvc.perform(authB(get("/api/v1/community/posts/" + myCommunityPostId)))
                .andExpect(status().isNotFound());
    }

    @Test
    void 남의_커뮤니티_글에_단_내_댓글은_지워지고_남의_답글은_삭제된_댓글_아래_남는다() throws Exception {
        withdrawA();

        // 답글 없는 내 댓글 · 내 답글은 물리 삭제, 사진도 삭제
        assertThat(count("select count(*) from community_comment where id = ?", myLoneCommunityCommentId)).isZero();
        assertThat(count("select count(*) from community_comment where id = ?", myReplyOnBCommunityCommentId)).isZero();
        assertThat(count("select count(*) from community_comment_image where comment_id = ?", myLoneCommunityCommentId))
                .isZero();
        // 남의 답글이 달린 내 댓글은 내용을 비운 soft delete, 남의 답글은 그대로
        assertThat(jdbcTemplate.queryForMap("select content, deleted_at from community_comment where id = ?",
                myRepliedCommunityCommentId))
                .satisfies(row -> {
                    assertThat(row.get("CONTENT")).isNull();
                    assertThat(row.get("DELETED_AT")).isNotNull();
                });
        assertThat(count("select count(*) from community_comment where id = ? and deleted_at is null",
                bReplyOnMyCommunityCommentId)).isEqualTo(1);

        mockMvc.perform(authB(get("/api/v1/community/posts/" + bCommunityPostId + "/comments")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.comments", hasSize(2)))
                .andExpect(jsonPath("$.data.comments[0].id").value(myRepliedCommunityCommentId))
                .andExpect(jsonPath("$.data.comments[0].isDeleted").value(true))
                .andExpect(jsonPath("$.data.comments[0].content").value(nullValue()))
                .andExpect(jsonPath("$.data.comments[0].replies[0].id").value(bReplyOnMyCommunityCommentId))
                .andExpect(jsonPath("$.data.comments[1].id").value(bCommunityCommentId))
                .andExpect(jsonPath("$.data.comments[1].replies", empty()));
    }

    @Test
    void 남의_살까말까에_단_내_댓글은_지워지고_답글_달린_댓글은_탈퇴한_뭉치_자리표시로_남는다() throws Exception {
        withdrawA();

        assertThat(count("select count(*) from should_i_buy_comment where id = ?", myCommentOnBPostId)).isZero();
        assertThat(count("select count(*) from should_i_buy_comment_image where comment_id = ?", myCommentOnBPostId))
                .isZero();
        assertThat(jdbcTemplate.queryForMap("select content, voted_type from should_i_buy_comment where id = ?",
                myRepliedCommentOnBPostId).values()).containsOnlyNulls();
        assertThat(count("select count(*) from should_i_buy_comment where id = ? and deleted_at is null",
                bReplyOnMyShouldIBuyCommentId)).isEqualTo(1);

        // 커뮤니티처럼 자리표시(deleted, 탈퇴한 뭉치) 아래 답글이 보이고, 자리표시는 댓글 수에서 빠진다
        mockMvc.perform(authB(get("/api/v1/should-i-buys/" + bBuyOrNotPostId + "/comments")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.commentCount").value(1))
                .andExpect(jsonPath("$.data.comments", hasSize(1)))
                .andExpect(jsonPath("$.data.comments[0].id").value(myRepliedCommentOnBPostId))
                .andExpect(jsonPath("$.data.comments[0].deleted").value(true))
                .andExpect(jsonPath("$.data.comments[0].author.nickname").value(Member.WITHDRAWN_NICKNAME))
                .andExpect(jsonPath("$.data.comments[0].author.profileImageUrl").value(nullValue()))
                .andExpect(jsonPath("$.data.comments[0].content").value(nullValue()))
                .andExpect(jsonPath("$.data.comments[0].imageUrls", empty()))
                .andExpect(jsonPath("$.data.comments[0].votedChoice").value(nullValue()))
                .andExpect(jsonPath("$.data.comments[0].replies[0].id").value(bReplyOnMyShouldIBuyCommentId))
                .andExpect(jsonPath("$.data.comments[0].replies[0].deleted").value(false))
                .andExpect(jsonPath("$.data.comments[0].replies[0].content").value("B 의 답글"));

        // 자리표시에는 답글을 달 수 없다
        mockMvc.perform(authB(post("/api/v1/should-i-buys/" + bBuyOrNotPostId + "/comments"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"답글\",\"visibility\":\"ALL\",\"parentId\":"
                                + myRepliedCommentOnBPostId + "}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void 남은_답글이_모두_지워지면_탈퇴한_뭉치_자리표시도_목록에서_빠진다() throws Exception {
        withdrawA();
        jdbcTemplate.update("update should_i_buy_comment set deleted_at = ? where id = ?", LocalDateTime.now(),
                bReplyOnMyShouldIBuyCommentId);

        mockMvc.perform(authB(get("/api/v1/should-i-buys/" + bBuyOrNotPostId + "/comments")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.commentCount").value(0))
                .andExpect(jsonPath("$.data.comments", empty()));
    }

    @Test
    void 채팅_글_사진_결산은_그대로_남고_작성자만_탈퇴한_뭉치로_보인다() throws Exception {
        withdrawA();

        assertThat(jdbcTemplate.queryForObject("select content from chat_message where id = ?", String.class,
                textMessageId)).isEqualTo("안녕");
        assertThat(jdbcTemplate.queryForObject("select image_url from chat_message where id = ?", String.class,
                imageMessageId)).isEqualTo("https://cdn.example.com/chat/1/x.png");
        assertThat(count("select recap_saved_amount from chat_message where id = ?", recapMessageId)).isEqualTo(52000);
        assertThat(jdbcTemplate.queryForObject("select content from chat_message where id = ?", String.class,
                bTextMessageId)).isEqualTo("남는 말");

        String byId = "$.data.messages[?(@.id == %d)]";
        mockMvc.perform(authB(get("/api/v1/groups/" + group.getId() + "/messages")))
                .andExpect(status().isOk())
                .andExpect(jsonPath(byId.formatted(textMessageId) + ".deleted").value(contains(false)))
                .andExpect(jsonPath(byId.formatted(textMessageId) + ".content").value(contains("안녕")))
                .andExpect(jsonPath(byId.formatted(textMessageId) + ".sender.nickname")
                        .value(contains(Member.WITHDRAWN_NICKNAME)))
                .andExpect(jsonPath(byId.formatted(textMessageId) + ".sender.profileImageUrl")
                        .value(contains(nullValue())))
                .andExpect(jsonPath(byId.formatted(imageMessageId) + ".deleted").value(contains(false)))
                .andExpect(jsonPath(byId.formatted(imageMessageId) + ".imageUrl")
                        .value(contains("https://cdn.example.com/chat/1/x.png")))
                .andExpect(jsonPath(byId.formatted(imageMessageId) + ".sender.nickname")
                        .value(contains(Member.WITHDRAWN_NICKNAME)))
                .andExpect(jsonPath(byId.formatted(recapMessageId) + ".deleted").value(contains(false)))
                .andExpect(jsonPath(byId.formatted(recapMessageId) + ".monthlyRecap.savedAmount").value(contains(52000)))
                .andExpect(jsonPath(byId.formatted(bTextMessageId) + ".deleted").value(contains(false)))
                .andExpect(jsonPath(byId.formatted(bTextMessageId) + ".content").value(contains("남는 말")))
                // 시스템 메시지(퇴장)는 그대로, 이름만 탈퇴한 뭉치
                .andExpect(jsonPath("$.data.messages[?(@.type == 'MEMBER_LEFT')].system.nickname")
                        .value(contains(Member.WITHDRAWN_NICKNAME)))
                .andExpect(jsonPath("$.data.messages[?(@.type == 'MEMBER_LEFT')].deleted").value(contains(false)))
                // 지워진 내역 · 살까말까를 담은 카드는 삭제된 카드로 보인다
                .andExpect(jsonPath(byId.formatted(transactionCardMessageId) + ".transactionCard.deleted")
                        .value(contains(true)))
                .andExpect(jsonPath(byId.formatted(myPostCardMessageId) + ".shouldIBuy.deleted")
                        .value(contains(true)));
    }

    @Test
    void 서랍_소비내역과_어제의_소비왕에_탈퇴한_회원이_나오지_않는다() throws Exception {
        LocalDate yesterday = LocalDate.now(ZoneId.of("Asia/Seoul")).minusDays(1);
        persist(DailySummary.create(em.find(Member.class, a.getId()), yesterday));
        persist(DailySummary.create(em.find(Member.class, b.getId()), yesterday));
        em.flush();
        jdbcTemplate.update("update daily_summary set expense = 10000 where date = ?", yesterday);
        jdbcTemplate.update("update group_member set joined_at = ? where group_id = ?",
                yesterday.minusDays(1).atStartOfDay(), group.getId());
        em.clear();
        String daily = "/api/v1/groups/" + group.getId() + "/daily-expenses?from=" + yesterday + "&to=" + yesterday;
        String ranking = "/api/v1/groups/" + group.getId() + "/expense-ranking/yesterday";
        mockMvc.perform(authB(get(daily)))
                .andExpect(jsonPath("$.data[0].members[?(@.memberId == " + a.getId() + ")]", hasSize(1)));
        mockMvc.perform(authB(get(ranking)))
                .andExpect(jsonPath("$.data.rankings[?(@.memberId == " + a.getId() + ")]", hasSize(1)));

        withdrawA();

        mockMvc.perform(authB(get(daily)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].members[?(@.memberId == " + a.getId() + ")]", empty()))
                .andExpect(jsonPath("$.data[0].members[?(@.memberId == " + b.getId() + ")]", hasSize(1)));
        mockMvc.perform(authB(get(ranking)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.rankings[?(@.memberId == " + a.getId() + ")]", empty()))
                .andExpect(jsonPath("$.data.rankings[?(@.memberId == " + b.getId() + ")]", hasSize(1)));
    }

    @Test
    void 다른_사람_글에_한_내_투표는_투표_수에_그대로_남는다() throws Exception {
        assertVoteCounts(bBuyOrNotPostId, 2, 1, 1);
        assertThat(count("select vote_count from should_i_buy_product where id = ?", choiceProductId)).isEqualTo(1);

        withdrawA();

        assertVoteCounts(bBuyOrNotPostId, 2, 1, 1);
        assertVoteCounts(bChoicePostId, 1, 0, 0);
        assertThat(count("select vote_count from should_i_buy_product where id = ?", choiceProductId)).isEqualTo(1);
        assertThat(count("select count(*) from should_i_buy_vote where should_i_buy_post_id = ?", bBuyOrNotPostId))
                .isEqualTo(2);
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
