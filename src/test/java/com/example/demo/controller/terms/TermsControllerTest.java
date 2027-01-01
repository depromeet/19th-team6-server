package com.example.demo.controller.terms;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.global.config.OpenApiConfig;
import com.example.demo.global.config.SecurityConfig;
import com.example.demo.global.config.WebMvcConfig;
import com.example.demo.global.security.jwt.JwtAuthenticationEntryPoint;
import com.example.demo.global.security.jwt.JwtProperties;
import com.example.demo.global.security.jwt.JwtProvider;
import com.example.demo.service.terms.TermsService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;

/** 실제 JSON 파일을 읽는 TermsService 를 그대로 띄워 확인한다. */
@WebMvcTest(controllers = TermsController.class)
@Import({TermsService.class, SecurityConfig.class, OpenApiConfig.class, WebMvcConfig.class, JwtProvider.class,
        JwtAuthenticationEntryPoint.class})
@EnableConfigurationProperties(JwtProperties.class)
class TermsControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtProvider jwtProvider;

    @Test
    void 서비스_이용약관_조회() throws Exception {
        mockMvc.perform(get("/api/v1/terms/SERVICE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.type").value("SERVICE"))
                .andExpect(jsonPath("$.data.title").value("서비스 이용약관"))
                .andExpect(jsonPath("$.data.effectiveDate").value("2027-01-01"))
                .andExpect(jsonPath("$.data.articles[0].title").value("제1조 (목적)"))
                .andExpect(jsonPath("$.data.articles[0].content").isNotEmpty());
    }

    @Test
    void 개인정보처리방침_조회() throws Exception {
        mockMvc.perform(get("/api/v1/terms/PRIVACY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.type").value("PRIVACY"))
                .andExpect(jsonPath("$.data.title").value("개인정보처리방침"))
                .andExpect(jsonPath("$.data.effectiveDate").value("2027-01-01"))
                .andExpect(jsonPath("$.data.articles.length()").value(2));
    }

    @Test
    void 토큰_없이도_200() throws Exception {
        mockMvc.perform(get("/api/v1/terms/SERVICE")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/terms/PRIVACY")).andExpect(status().isOk());
    }

    @Test
    void 토큰이_있어도_200() throws Exception {
        mockMvc.perform(get("/api/v1/terms/SERVICE")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(7L)))
                .andExpect(status().isOk());
    }

    @Test
    void 없는_type_은_404() throws Exception {
        mockMvc.perform(get("/api/v1/terms/MARKETING"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TM001"));
    }
}
