package com.example.demo.controller.member;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.dto.member.CommunityProfileResponse;
import com.example.demo.exception.member.MemberErrorCode;
import com.example.demo.global.config.OpenApiConfig;
import com.example.demo.global.config.SecurityConfig;
import com.example.demo.global.config.WebMvcConfig;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.security.jwt.JwtAuthenticationEntryPoint;
import com.example.demo.global.security.jwt.JwtProperties;
import com.example.demo.global.security.jwt.JwtProvider;
import com.example.demo.service.member.MemberService;
import java.util.List;
import org.junit.jupiter.api.Test;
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

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtProvider jwtProvider;

    @MockitoBean
    private MemberService memberService;

    @Test
    void 닉네임을_설정하면_닉네임을_돌려준다() throws Exception {
        given(memberService.updateCommunityProfile(MEMBER_ID, "절약왕Moong1"))
                .willReturn(new CommunityProfileResponse("절약왕Moong1"));

        mockMvc.perform(auth(patch(URL)).content("{\"communityNickname\":\"절약왕Moong1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.communityNickname").value("절약왕Moong1"));
    }

    @Test
    void 닉네임_형식이_틀리면_400() throws Exception {
        for (String nickname : List.of("", "절약 왕", "열한글자닉네임입니다요", "abc!", "ㄱㄴㄷ", "😀")) {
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

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(MEMBER_ID))
                .contentType(MediaType.APPLICATION_JSON);
    }
}
