package com.example.demo.controller.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.dto.member.CommunityProfileResponse;
import com.example.demo.dto.member.MyInfoResponse;
import com.example.demo.dto.member.NotificationSettingsResponse;
import com.example.demo.dto.member.NotificationSettingsUpdateRequest;
import com.example.demo.dto.member.OnboardingRequest;
import com.example.demo.dto.member.ProfileUpdateRequest;
import com.example.demo.dto.member.WithdrawalRequest;
import com.example.demo.dto.member.WithdrawalSummaryResponse;
import com.example.demo.entity.member.Provider;
import com.example.demo.entity.withdrawal.WithdrawalReasonType;
import com.example.demo.exception.member.MemberErrorCode;
import com.example.demo.global.config.OpenApiConfig;
import com.example.demo.global.config.SecurityConfig;
import com.example.demo.global.config.WebMvcConfig;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.security.jwt.JwtAuthenticationEntryPoint;
import com.example.demo.global.security.jwt.JwtProperties;
import com.example.demo.global.security.jwt.JwtProvider;
import com.example.demo.service.member.MemberService;
import com.example.demo.service.member.NotificationSettingService;
import com.example.demo.service.member.WithdrawalService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(controllers = MemberController.class)
@Import({SecurityConfig.class, OpenApiConfig.class, WebMvcConfig.class, JwtProvider.class,
        JwtAuthenticationEntryPoint.class})
@EnableConfigurationProperties(JwtProperties.class)
class MemberControllerTest {

    private static final long MEMBER_ID = 7L;
    private static final String URL = "/api/v1/members/me/community-profile";
    private static final String ONBOARDING_URL = "/api/v1/members/me/onboarding";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtProvider jwtProvider;

    @MockitoBean
    private MemberService memberService;
    @MockitoBean
    private NotificationSettingService notificationSettingService;
    @MockitoBean
    private WithdrawalService withdrawalService;

    @Test
    void 내_정보를_조회한다() throws Exception {
        given(memberService.getMyInfo(MEMBER_ID))
                .willReturn(new MyInfoResponse(MEMBER_ID, "사용자1234", null, null, Provider.APPLE, false, false));

        mockMvc.perform(auth(get("/api/v1/members/me")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.memberId").value(MEMBER_ID))
                .andExpect(jsonPath("$.data.nickname").value("사용자1234"))
                .andExpect(jsonPath("$.data.profileImageUrl").isEmpty())
                .andExpect(jsonPath("$.data.communityNickname").isEmpty())
                .andExpect(jsonPath("$.data.provider").value("APPLE"))
                .andExpect(jsonPath("$.data.onboardingCompleted").value(false))
                .andExpect(jsonPath("$.data.marketingAgreed").value(false));
    }

    @Test
    void 온보딩하면_내_정보와_같은_형식으로_돌려준다() throws Exception {
        given(memberService.completeOnboarding(eq(MEMBER_ID), any()))
                .willReturn(new MyInfoResponse(MEMBER_ID, "뭉치", null, null, Provider.KAKAO, true, true));

        mockMvc.perform(auth(post(ONBOARDING_URL)).content(onboardingBody("뭉치", true, true, true, "true")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.memberId").value(MEMBER_ID))
                .andExpect(jsonPath("$.data.nickname").value("뭉치"))
                .andExpect(jsonPath("$.data.provider").value("KAKAO"))
                .andExpect(jsonPath("$.data.onboardingCompleted").value(true))
                .andExpect(jsonPath("$.data.marketingAgreed").value(true));

        ArgumentCaptor<OnboardingRequest> captor = ArgumentCaptor.forClass(OnboardingRequest.class);
        verify(memberService).completeOnboarding(eq(MEMBER_ID), captor.capture());
        assertThat(captor.getValue().nickname()).isEqualTo("뭉치");
        assertThat(captor.getValue().marketingAgreed()).isTrue();
    }

    @Test
    void 온보딩_마케팅_동의는_생략하거나_null_이어도_된다() throws Exception {
        given(memberService.completeOnboarding(eq(MEMBER_ID), any()))
                .willReturn(new MyInfoResponse(MEMBER_ID, "뭉치", null, null, Provider.KAKAO, true, false));

        mockMvc.perform(auth(post(ONBOARDING_URL)).content(
                        "{\"nickname\":\"뭉치\",\"agreeAge14\":true,\"agreeTerms\":true,\"agreePrivacy\":true}"))
                .andExpect(status().isOk());
        mockMvc.perform(auth(post(ONBOARDING_URL)).content(onboardingBody("뭉치", true, true, true, "null")))
                .andExpect(status().isOk());
        mockMvc.perform(auth(post(ONBOARDING_URL)).content(onboardingBody("뭉치", true, true, true, "false")))
                .andExpect(status().isOk());

        ArgumentCaptor<OnboardingRequest> captor = ArgumentCaptor.forClass(OnboardingRequest.class);
        verify(memberService, times(3)).completeOnboarding(eq(MEMBER_ID), captor.capture());
        assertThat(captor.getAllValues()).allSatisfy(request -> assertThat(request.marketingAgreed()).isFalse());
    }

    @Test
    void 온보딩_필수_약관에_동의하지_않으면_400() throws Exception {
        for (String body : List.of(
                onboardingBody("뭉치", false, true, true, "true"),
                onboardingBody("뭉치", true, false, true, "true"),
                // 필수 항목 null · 누락
                "{\"nickname\":\"뭉치\",\"agreeAge14\":null,\"agreeTerms\":true,\"agreePrivacy\":true}",
                "{\"nickname\":\"뭉치\",\"agreeTerms\":true,\"agreePrivacy\":true}",
                "{\"nickname\":\"뭉치\",\"agreeAge14\":true,\"agreePrivacy\":true}")) {
            mockMvc.perform(auth(post(ONBOARDING_URL)).content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("C001"));
        }
        verifyNoInteractions(memberService);
    }

    @Test
    void 온보딩_개인정보_동의는_생략하거나_null이거나_false여도_된다() throws Exception {
        given(memberService.completeOnboarding(eq(MEMBER_ID), any()))
                .willReturn(new MyInfoResponse(MEMBER_ID, "뭉치", null, null, Provider.KAKAO, true, false));

        mockMvc.perform(auth(post(ONBOARDING_URL)).content(
                        "{\"nickname\":\"뭉치\",\"agreeAge14\":true,\"agreeTerms\":true}"))
                .andExpect(status().isOk());
        mockMvc.perform(auth(post(ONBOARDING_URL)).content(
                        "{\"nickname\":\"뭉치\",\"agreeAge14\":true,\"agreeTerms\":true,\"agreePrivacy\":null}"))
                .andExpect(status().isOk());
        mockMvc.perform(auth(post(ONBOARDING_URL)).content(onboardingBody("뭉치", true, true, false, "false")))
                .andExpect(status().isOk());

        verify(memberService, times(3)).completeOnboarding(eq(MEMBER_ID), any());
    }

    @Test
    void 온보딩_닉네임_규칙을_어기면_400() throws Exception {
        // 10자 초과(자음 포함), 특수문자, 자음 + 특수문자, 공백(가운데 · 앞뒤 · 공백만), 빈 값, 이모지
        for (String nickname : List.of("열한글자닉네임입니다요", "abcdefghijk", "ㅋㅋㅋㅋㅋㅋㅋㅋㅋㅋㅋ", "뭉치!", "moong_chi", "ㄱㄴㄷ!", "ㅋ ㅋ",
                "뭉 치", " 뭉치", "뭉치 ", " ", "", "😀")) {
            mockMvc.perform(auth(post(ONBOARDING_URL)).content(onboardingBody(nickname, true, true, true, "false")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("C001"));
        }
        mockMvc.perform(auth(post(ONBOARDING_URL)).content(
                        "{\"agreeAge14\":true,\"agreeTerms\":true,\"agreePrivacy\":true}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(memberService);
    }

    @Test
    void 온보딩_닉네임은_한글_자음_모음_영어_숫자_1자에서_10자까지_허용한다() throws Exception {
        given(memberService.completeOnboarding(eq(MEMBER_ID), any()))
                .willReturn(new MyInfoResponse(MEMBER_ID, "뭉", null, null, Provider.KAKAO, true, false));

        for (String nickname : List.of("뭉", "a", "1", "ㄱ", "ㅏ", "ㅋㅋㅋ", "ㅠㅠ", "뭉치ㅋㅋ", "ㄱㅏMoong1", "뭉치Moong10", "열글자닉네임입니다요", "ㅋㅋㅋㅋㅋㅋㅋㅋㅋㅋ")) {
            mockMvc.perform(auth(post(ONBOARDING_URL)).content(onboardingBody(nickname, true, true, true, "false")))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void 이미_온보딩한_회원이_다시_호출하면_409() throws Exception {
        given(memberService.completeOnboarding(eq(MEMBER_ID), any()))
                .willThrow(new BusinessException(MemberErrorCode.ONBOARDING_ALREADY_COMPLETED));

        mockMvc.perform(auth(post(ONBOARDING_URL)).content(onboardingBody("뭉치", true, true, true, "false")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("M003"));
    }

    private static String onboardingBody(String nickname, boolean age14, boolean terms, boolean privacy,
                                         String marketing) {
        return "{\"nickname\":\"" + nickname + "\",\"agreeAge14\":" + age14 + ",\"agreeTerms\":" + terms
                + ",\"agreePrivacy\":" + privacy + ",\"agreeMarketing\":" + marketing + "}";
    }

    @Test
    void 프로필을_수정한다_사진이_null_이면_기본_이미지() throws Exception {
        given(memberService.updateProfile(eq(MEMBER_ID), any()))
                .willReturn(new MyInfoResponse(MEMBER_ID, "뭉치Moong10", null, null, Provider.KAKAO, true, false));

        mockMvc.perform(auth(patch("/api/v1/members/me/profile"))
                        .content("{\"nickname\":\"뭉치Moong10\",\"profileImageUrl\":null}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nickname").value("뭉치Moong10"));

        ArgumentCaptor<ProfileUpdateRequest> captor = ArgumentCaptor.forClass(ProfileUpdateRequest.class);
        verify(memberService).updateProfile(eq(MEMBER_ID), captor.capture());
        assertThat(captor.getValue().profileImageUrl()).isNull();
    }

    @Test
    void 프로필_닉네임은_한글_자음_모음을_허용한다() throws Exception {
        given(memberService.updateProfile(eq(MEMBER_ID), any()))
                .willReturn(new MyInfoResponse(MEMBER_ID, "ㅋㅋ", null, null, Provider.KAKAO, true, false));

        for (String nickname : List.of("ㄱ", "ㅏ", "ㅋㅋㅋ", "뭉치ㅠㅠ", "ㄱㅏMoong1")) {
            mockMvc.perform(auth(patch("/api/v1/members/me/profile"))
                            .content("{\"nickname\":\"" + nickname + "\"}"))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void 프로필_닉네임_규칙을_어기면_400() throws Exception {
        // 10자 초과(자음 포함), 특수문자, 자음 + 특수문자, 공백(가운데 · 앞뒤 · 공백만), 빈 값, 이모지
        for (String nickname : List.of("열한글자닉네임입니다요", "abcdefghijk", "ㅋㅋㅋㅋㅋㅋㅋㅋㅋㅋㅋ", "뭉치!", "moong_chi", "ㄱㄴㄷ!", "ㅋ ㅋ",
                "뭉 치", " 뭉치", "뭉치 ", " ", "", "😀")) {
            mockMvc.perform(auth(patch("/api/v1/members/me/profile"))
                            .content("{\"nickname\":\"" + nickname + "\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("C001"));
        }
        mockMvc.perform(auth(patch("/api/v1/members/me/profile")).content("{}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(auth(patch("/api/v1/members/me/profile"))
                        .content("{\"nickname\":\"뭉치\",\"profileImageUrl\":\"not-a-url\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(memberService);
    }

    @Test
    void 로그아웃하면_200() throws Exception {
        mockMvc.perform(auth(post("/api/v1/members/me/logout")))
                .andExpect(status().isOk());
        verify(memberService).logout(MEMBER_ID);
    }

    @Test
    void 알림_설정을_조회한다() throws Exception {
        given(notificationSettingService.get(MEMBER_ID))
                .willReturn(new NotificationSettingsResponse(true, true, true, false, true, false, true));

        mockMvc.perform(auth(get("/api/v1/members/me/notification-settings")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.shouldIBuyResult").value(true))
                .andExpect(jsonPath("$.data.commentOnMyPost").value(false))
                .andExpect(jsonPath("$.data.recordReminder").value(false))
                .andExpect(jsonPath("$.data.monthlyRecap").value(true));
    }

    @Test
    void 알림_설정은_보낸_항목만_넘긴다() throws Exception {
        given(notificationSettingService.update(eq(MEMBER_ID), any()))
                .willReturn(new NotificationSettingsResponse(true, true, true, false, true, true, true));

        mockMvc.perform(auth(patch("/api/v1/members/me/notification-settings"))
                        .content("{\"recordReminder\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recordReminder").value(true));

        ArgumentCaptor<NotificationSettingsUpdateRequest> captor =
                ArgumentCaptor.forClass(NotificationSettingsUpdateRequest.class);
        verify(notificationSettingService).update(eq(MEMBER_ID), captor.capture());
        assertThat(captor.getValue().recordReminder()).isTrue();
        assertThat(captor.getValue().groupMessage()).isNull();
    }

    @Test
    void 알림_설정_값이_불리언이_아니면_400() throws Exception {
        mockMvc.perform(auth(patch("/api/v1/members/me/notification-settings"))
                        .content("{\"groupMessage\":\"yes\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(notificationSettingService);
    }

    @Test
    void 인증_없이_호출하면_401() throws Exception {
        for (MockHttpServletRequestBuilder request : List.of(get("/api/v1/members/me"),
                patch("/api/v1/members/me/profile").content("{\"nickname\":\"뭉치\"}"),
                post("/api/v1/members/me/logout"),
                post(ONBOARDING_URL).content("{\"nickname\":\"뭉치\",\"agreeAge14\":true,\"agreeTerms\":true,\"agreePrivacy\":true}"),
                get("/api/v1/members/me/notification-settings"),
                patch("/api/v1/members/me/notification-settings").content("{}"),
                get("/api/v1/members/me/withdrawal-summary"),
                delete("/api/v1/members/me").content("{}"))) {
            mockMvc.perform(request.contentType(MediaType.APPLICATION_JSON))
                    .andExpect(status().isUnauthorized());
        }
        verifyNoInteractions(memberService, notificationSettingService, withdrawalService);
    }

    @Test
    void 닉네임을_설정하면_닉네임을_돌려준다() throws Exception {
        given(memberService.updateCommunityProfile(MEMBER_ID, "절약왕Moong1"))
                .willReturn(new CommunityProfileResponse("절약왕Moong1"));

        mockMvc.perform(auth(patch(URL)).content("{\"communityNickname\":\"절약왕Moong1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.communityNickname").value("절약왕Moong1"));
    }

    @Test
    void 커뮤니티_닉네임은_한글_자음_모음을_허용한다() throws Exception {
        given(memberService.updateCommunityProfile(eq(MEMBER_ID), any()))
                .willReturn(new CommunityProfileResponse("ㅋㅋ"));

        for (String nickname : List.of("ㄱ", "ㅏ", "ㅋㅋㅋ", "절약왕ㅋㅋ", "ㄱㅏMoong1")) {
            mockMvc.perform(auth(patch(URL)).content("{\"communityNickname\":\"" + nickname + "\"}"))
                    .andExpect(status().isOk());
        }
    }

    @Test
    void 닉네임_형식이_틀리면_400() throws Exception {
        for (String nickname : List.of("", "절약 왕", "열한글자닉네임입니다요", "abc!", "ㄱㄴ!", "ㅋ ㅋ", "😀")) {
            mockMvc.perform(auth(patch(URL)).content("{\"communityNickname\":\"" + nickname + "\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("C001"));
        }
        mockMvc.perform(auth(patch(URL)).content("{}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(memberService);
    }

    @Test
    void 중복이면_409() throws Exception {
        given(memberService.updateCommunityProfile(MEMBER_ID, "뭉치"))
                .willThrow(new BusinessException(MemberErrorCode.DUPLICATE_COMMUNITY_NICKNAME));

        mockMvc.perform(auth(patch(URL)).content("{\"communityNickname\":\"뭉치\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("M002"));
    }

    @Test
    void 탈퇴_안내_정보를_조회한다() throws Exception {
        given(withdrawalService.getSummary(MEMBER_ID)).willReturn(new WithdrawalSummaryResponse(128, 5));

        mockMvc.perform(auth(get("/api/v1/members/me/withdrawal-summary")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.transactionCount").value(128))
                .andExpect(jsonPath("$.data.shouldIBuyCount").value(5));
    }

    @Test
    void 사유와_내용을_넘겨_탈퇴한다() throws Exception {
        mockMvc.perform(auth(delete("/api/v1/members/me"))
                        .content("{\"reasons\":[\"TOO_TEDIOUS\",\"OTHER_APP\"],\"content\":\"잘 썼어요\"}"))
                .andExpect(status().isOk());

        ArgumentCaptor<WithdrawalRequest> captor = ArgumentCaptor.forClass(WithdrawalRequest.class);
        verify(withdrawalService).withdraw(eq(MEMBER_ID), captor.capture());
        assertThat(captor.getValue().reasons())
                .containsExactly(WithdrawalReasonType.TOO_TEDIOUS, WithdrawalReasonType.OTHER_APP);
        assertThat(captor.getValue().content()).isEqualTo("잘 썼어요");
    }

    @Test
    void 사유_없이_본문_없이도_탈퇴할_수_있다() throws Exception {
        mockMvc.perform(auth(delete("/api/v1/members/me")))
                .andExpect(status().isOk());
        mockMvc.perform(auth(delete("/api/v1/members/me")).content("{\"reasons\":[]}"))
                .andExpect(status().isOk());

        ArgumentCaptor<WithdrawalRequest> captor = ArgumentCaptor.forClass(WithdrawalRequest.class);
        verify(withdrawalService, org.mockito.Mockito.times(2)).withdraw(eq(MEMBER_ID), captor.capture());
        assertThat(captor.getAllValues()).allSatisfy(request -> assertThat(request.reasonsOrEmpty()).isEmpty());
    }

    @Test
    void 사유_값이_틀리거나_내용이_500자를_넘으면_400() throws Exception {
        mockMvc.perform(auth(delete("/api/v1/members/me")).content("{\"reasons\":[\"BORING\"]}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(auth(delete("/api/v1/members/me")).content("{\"reasons\":[null]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("C001"));
        mockMvc.perform(auth(delete("/api/v1/members/me")).content("{\"content\":\"" + "가".repeat(501) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("C001"));
        verifyNoInteractions(withdrawalService);
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(MEMBER_ID))
                .contentType(MediaType.APPLICATION_JSON);
    }
}
