package com.example.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.dto.auth.LoginResponse;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.Provider;
import com.example.demo.entity.member.TermsAgreement;
import com.example.demo.global.security.jwt.JwtProvider;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.repository.member.TermsAgreementRepository;
import com.example.demo.service.auth.MemberAuthService;
import com.example.demo.service.auth.SocialProfile;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** 시큐리티 필터 체인 + 실제 DB 로 로그인 → 온보딩 흐름을 검증한다. 테스트마다 롤백한다. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class OnboardingIntegrationTest {

    private static final SocialProfile KAKAO = new SocialProfile(Provider.KAKAO, "onboarding-1", "카카오 닉네임 :)", null);
    private static final String ONBOARDING_URL = "/api/v1/members/me/onboarding";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private MemberAuthService memberAuthService;
    @Autowired
    private MemberRepository memberRepository;
    @Autowired
    private TermsAgreementRepository termsAgreementRepository;
    @Autowired
    private JwtProvider jwtProvider;
    @Autowired
    private EntityManager em;

    @Test
    void 온보딩을_끝내기_전에는_다시_로그인해도_isNewMember_가_true_이고_끝낸_뒤에는_false() throws Exception {
        LoginResponse first = memberAuthService.loginOrSignUp(KAKAO);
        assertThat(first.isNewMember()).isTrue();

        // 온보딩 도중 앱을 껐다 켜서 다시 로그인
        LoginResponse relogin = memberAuthService.loginOrSignUp(KAKAO);
        assertThat(relogin.isNewMember()).isTrue();
        assertThat(memberRepository.findAll()).hasSize(1);

        onboard(relogin, "뭉치", false).andExpect(status().isOk());
        flushAndClear();

        assertThat(memberAuthService.loginOrSignUp(KAKAO).isNewMember()).isFalse();
    }

    @Test
    void 애플도_온보딩을_끝내야_isNewMember_가_false() throws Exception {
        SocialProfile apple = new SocialProfile(Provider.APPLE, "001234.onboarding", null, null);
        LoginResponse login = memberAuthService.loginOrSignUp(apple);
        assertThat(login.isNewMember()).isTrue();
        assertThat(memberAuthService.loginOrSignUp(apple).isNewMember()).isTrue();

        onboard(login, "Apple1", true).andExpect(status().isOk());
        flushAndClear();

        assertThat(memberAuthService.loginOrSignUp(apple).isNewMember()).isFalse();
    }

    @Test
    void 온보딩하면_닉네임과_약관_동의_기록을_저장하고_내_정보_형식으로_돌려준다() throws Exception {
        LoginResponse login = memberAuthService.loginOrSignUp(KAKAO);

        // 온보딩 전 내 정보
        mockMvc.perform(auth(get("/api/v1/members/me"), login))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nickname").value("카카오 닉네임 :)"))
                .andExpect(jsonPath("$.data.onboardingCompleted").value(false))
                .andExpect(jsonPath("$.data.marketingAgreed").value(false));

        onboard(login, "뭉치Moong1", true)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.memberId").value(memberId(login)))
                .andExpect(jsonPath("$.data.nickname").value("뭉치Moong1"))
                .andExpect(jsonPath("$.data.provider").value("KAKAO"))
                .andExpect(jsonPath("$.data.onboardingCompleted").value(true))
                .andExpect(jsonPath("$.data.marketingAgreed").value(true));
        flushAndClear();

        Member member = memberRepository.findById(memberId(login)).orElseThrow();
        assertThat(member.getNickname()).isEqualTo("뭉치Moong1");
        assertThat(member.getOnboardingCompletedAt()).isNotNull();

        TermsAgreement agreement = termsAgreementRepository.findByMemberId(member.getId()).orElseThrow();
        assertThat(agreement.isAge14Agreed()).isTrue();
        assertThat(agreement.isTermsAgreed()).isTrue();
        assertThat(agreement.isPrivacyAgreed()).isTrue();
        assertThat(agreement.isMarketingAgreed()).isTrue();
        assertThat(agreement.getAge14AgreedAt()).isEqualTo(member.getOnboardingCompletedAt());
        assertThat(agreement.getTermsAgreedAt()).isEqualTo(member.getOnboardingCompletedAt());
        assertThat(agreement.getPrivacyAgreedAt()).isEqualTo(member.getOnboardingCompletedAt());
        assertThat(agreement.getMarketingUpdatedAt()).isEqualTo(member.getOnboardingCompletedAt());

        mockMvc.perform(auth(get("/api/v1/members/me"), login))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nickname").value("뭉치Moong1"))
                .andExpect(jsonPath("$.data.onboardingCompleted").value(true))
                .andExpect(jsonPath("$.data.marketingAgreed").value(true));
    }

    @Test
    void 마케팅에_동의하지_않으면_marketingAgreed_는_false() throws Exception {
        LoginResponse login = memberAuthService.loginOrSignUp(KAKAO);

        onboard(login, "뭉치", false)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.marketingAgreed").value(false));
        flushAndClear();

        assertThat(termsAgreementRepository.findByMemberId(memberId(login)).orElseThrow().isMarketingAgreed())
                .isFalse();
        mockMvc.perform(auth(get("/api/v1/members/me"), login))
                .andExpect(jsonPath("$.data.onboardingCompleted").value(true))
                .andExpect(jsonPath("$.data.marketingAgreed").value(false));
    }

    @Test
    void 이미_온보딩한_회원이_다시_호출하면_409_이고_기존_값은_그대로다() throws Exception {
        LoginResponse login = memberAuthService.loginOrSignUp(KAKAO);
        onboard(login, "뭉치", true).andExpect(status().isOk());
        flushAndClear();

        onboard(login, "다른이름", false)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("M003"));
        flushAndClear();

        assertThat(memberRepository.findById(memberId(login)).orElseThrow().getNickname()).isEqualTo("뭉치");
        assertThat(termsAgreementRepository.findAll()).hasSize(1);
        assertThat(termsAgreementRepository.findByMemberId(memberId(login)).orElseThrow().isMarketingAgreed())
                .isTrue();
    }

    @Test
    void 필수_약관에_동의하지_않으면_400_이고_온보딩되지_않는다() throws Exception {
        LoginResponse login = memberAuthService.loginOrSignUp(KAKAO);

        mockMvc.perform(auth(post(ONBOARDING_URL), login).content(
                        "{\"nickname\":\"뭉치\",\"agreeAge14\":true,\"agreeTerms\":true,\"agreePrivacy\":false}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("C001"));
        flushAndClear();

        assertThat(memberRepository.findById(memberId(login)).orElseThrow().isOnboardingCompleted()).isFalse();
        assertThat(termsAgreementRepository.findAll()).isEmpty();
        assertThat(memberAuthService.loginOrSignUp(KAKAO).isNewMember()).isTrue();
    }

    @Test
    void 온보딩한_회원이_탈퇴하고_다시_가입하면_온보딩부터_한다() throws Exception {
        LoginResponse login = memberAuthService.loginOrSignUp(KAKAO);
        onboard(login, "뭉치", true).andExpect(status().isOk());
        mockMvc.perform(auth(delete("/api/v1/members/me"), login)).andExpect(status().isOk());
        flushAndClear();

        LoginResponse again = memberAuthService.loginOrSignUp(KAKAO);

        assertThat(again.isNewMember()).isTrue();
        assertThat(memberId(again)).isNotEqualTo(memberId(login));
        mockMvc.perform(auth(get("/api/v1/members/me"), again))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.onboardingCompleted").value(false))
                .andExpect(jsonPath("$.data.marketingAgreed").value(false));
        onboard(again, "다시뭉치", false).andExpect(status().isOk());
    }

    private ResultActions onboard(LoginResponse login, String nickname, boolean marketing) throws Exception {
        return mockMvc.perform(auth(post(ONBOARDING_URL), login).content(
                "{\"nickname\":\"" + nickname + "\",\"agreeAge14\":true,\"agreeTerms\":true,\"agreePrivacy\":true,"
                        + "\"agreeMarketing\":" + marketing + "}"));
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder, LoginResponse login) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + login.accessToken())
                .contentType(MediaType.APPLICATION_JSON);
    }

    private Long memberId(LoginResponse login) {
        return jwtProvider.getMemberIdFromAccessToken(login.accessToken()).orElseThrow();
    }

    private void flushAndClear() {
        em.flush();
        em.clear();
    }
}
