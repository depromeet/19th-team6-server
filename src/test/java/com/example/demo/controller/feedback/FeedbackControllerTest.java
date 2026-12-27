package com.example.demo.controller.feedback;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.dto.feedback.FeedbackRequest;
import com.example.demo.entity.feedback.FeedbackType;
import com.example.demo.global.config.OpenApiConfig;
import com.example.demo.global.config.SecurityConfig;
import com.example.demo.global.config.WebMvcConfig;
import com.example.demo.global.security.jwt.JwtAuthenticationEntryPoint;
import com.example.demo.global.security.jwt.JwtProperties;
import com.example.demo.global.security.jwt.JwtProvider;
import com.example.demo.service.feedback.FeedbackService;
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

@WebMvcTest(controllers = FeedbackController.class)
@Import({SecurityConfig.class, OpenApiConfig.class, WebMvcConfig.class, JwtProvider.class,
        JwtAuthenticationEntryPoint.class})
@EnableConfigurationProperties(JwtProperties.class)
class FeedbackControllerTest {

    private static final long MEMBER_ID = 7L;
    private static final String URL = "/api/v1/feedbacks";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtProvider jwtProvider;

    @MockitoBean
    private FeedbackService feedbackService;

    @Test
    void 의견을_보낸다_500자까지_허용() throws Exception {
        String content = "가".repeat(500);
        mockMvc.perform(auth(post(URL)).content(body("BUG", content)))
                .andExpect(status().isOk());
        verify(feedbackService).send(eq(MEMBER_ID), eq(new FeedbackRequest(FeedbackType.BUG, content)));
    }

    @Test
    void 내용이_500자를_넘으면_400() throws Exception {
        mockMvc.perform(auth(post(URL)).content(body("FEATURE", "가".repeat(501))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("C001"));
        verifyNoInteractions(feedbackService);
    }

    @Test
    void 내용이_비었거나_종류가_잘못되면_400() throws Exception {
        mockMvc.perform(auth(post(URL)).content(body("ETC", " "))).andExpect(status().isBadRequest());
        mockMvc.perform(auth(post(URL)).content(body("UNKNOWN", "내용"))).andExpect(status().isBadRequest());
        mockMvc.perform(auth(post(URL)).content("{\"content\":\"내용\"}")).andExpect(status().isBadRequest());
        verifyNoInteractions(feedbackService);
    }

    @Test
    void 인증_없이_호출하면_401() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(body("ETC", "내용")))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(feedbackService);
    }

    private static String body(String type, String content) {
        return "{\"type\":\"" + type + "\",\"content\":\"" + content + "\"}";
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(MEMBER_ID))
                .contentType(MediaType.APPLICATION_JSON);
    }
}
