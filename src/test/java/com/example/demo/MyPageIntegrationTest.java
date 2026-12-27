package com.example.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.dto.auth.LoginResponse;
import com.example.demo.entity.member.Provider;
import com.example.demo.repository.auth.RefreshTokenRepository;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.service.auth.MemberAuthService;
import com.example.demo.service.auth.SocialProfile;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/** 시큐리티 필터 체인 + 실제 DB 로 로그아웃 → reissue 401 과 프로필 수정 흐름을 검증한다. */
@SpringBootTest
@AutoConfigureMockMvc
class MyPageIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private MemberAuthService memberAuthService;
    @Autowired
    private RefreshTokenRepository refreshTokenRepository;
    @Autowired
    private MemberRepository memberRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    private SocialProfile profile;
    private Long memberId;
    private LoginResponse login;

    @BeforeEach
    void setUp() {
        profile = new SocialProfile(Provider.KAKAO, "my-page-" + System.nanoTime(), "카카오 닉네임 :)", null);
        login = memberAuthService.loginOrSignUp(profile);
        memberId = memberRepository.findByProviderAndProviderId(profile.provider(), profile.providerId())
                .orElseThrow().getId();
    }

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("delete from refresh_token where member_id = ?", memberId);
        jdbcTemplate.update("delete from member where id = ?", memberId);
    }

    @Test
    void 로그아웃하면_refresh_token_이_지워져_reissue_가_401() throws Exception {
        String accessToken = login.accessToken();
        String refreshToken = login.refreshToken();

        mockMvc.perform(post("/api/v1/members/me/logout").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk());
        assertThat(refreshTokenRepository.findByMemberId(memberId)).isEmpty();

        mockMvc.perform(post("/api/v1/auth/reissue")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refreshToken\":\"" + refreshToken + "\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("A007"));

        // 이미 로그아웃했어도 200
        mockMvc.perform(post("/api/v1/members/me/logout").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk());
    }

    @Test
    void 기존_닉네임은_그대로_보이고_수정한_닉네임은_다시_로그인해도_유지된다() throws Exception {
        String bearer = "Bearer " + login.accessToken();

        mockMvc.perform(get("/api/v1/members/me").header(HttpHeaders.AUTHORIZATION, bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.memberId").value(memberId))
                .andExpect(jsonPath("$.data.nickname").value("카카오 닉네임 :)"))
                .andExpect(jsonPath("$.data.provider").value("KAKAO"));

        mockMvc.perform(patch("/api/v1/members/me/profile").header(HttpHeaders.AUTHORIZATION, bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nickname\":\"뭉치\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nickname").value("뭉치"));

        LoginResponse again = memberAuthService.loginOrSignUp(profile);
        mockMvc.perform(get("/api/v1/members/me").header(HttpHeaders.AUTHORIZATION, "Bearer " + again.accessToken()))
                .andExpect(jsonPath("$.data.nickname").value("뭉치"));
    }
}
