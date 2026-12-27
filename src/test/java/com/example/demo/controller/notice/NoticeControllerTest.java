package com.example.demo.controller.notice;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.dto.notice.NoticeDetailResponse;
import com.example.demo.dto.notice.NoticeListResponse;
import com.example.demo.dto.notice.NoticeSummaryResponse;
import com.example.demo.exception.notice.NoticeErrorCode;
import com.example.demo.global.config.OpenApiConfig;
import com.example.demo.global.config.SecurityConfig;
import com.example.demo.global.config.WebMvcConfig;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.security.jwt.JwtAuthenticationEntryPoint;
import com.example.demo.global.security.jwt.JwtProperties;
import com.example.demo.global.security.jwt.JwtProvider;
import com.example.demo.service.notice.NoticeService;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@WebMvcTest(controllers = NoticeController.class)
@Import({SecurityConfig.class, OpenApiConfig.class, WebMvcConfig.class, JwtProvider.class,
        JwtAuthenticationEntryPoint.class})
@EnableConfigurationProperties(JwtProperties.class)
class NoticeControllerTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtProvider jwtProvider;

    @MockitoBean
    private NoticeService noticeService;

    @Test
    void 공지_목록은_기본_page_0_size_20() throws Exception {
        given(noticeService.getNotices(0, 20)).willReturn(new NoticeListResponse(
                List.of(new NoticeSummaryResponse(2L, "새 공지", LocalDateTime.of(2026, 12, 28, 10, 0))),
                0, 20, 1, false));

        mockMvc.perform(auth(get("/api/v1/notices")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].id").value(2))
                .andExpect(jsonPath("$.data.items[0].title").value("새 공지"))
                .andExpect(jsonPath("$.data.items[0].createdAt").value("2026-12-28T10:00:00+09:00"))
                .andExpect(jsonPath("$.data.hasNext").value(false));
    }

    @Test
    void 공지_상세() throws Exception {
        given(noticeService.getNotice(1L)).willReturn(
                new NoticeDetailResponse(1L, "제목", "본문", LocalDateTime.of(2026, 12, 28, 10, 0)));

        mockMvc.perform(auth(get("/api/v1/notices/1")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.title").value("제목"))
                .andExpect(jsonPath("$.data.body").value("본문"));
    }

    @Test
    void 없는_공지는_404() throws Exception {
        given(noticeService.getNotice(999L)).willThrow(new BusinessException(NoticeErrorCode.NOTICE_NOT_FOUND));

        mockMvc.perform(auth(get("/api/v1/notices/999")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("N001"));
    }

    @Test
    void 인증_없이_호출하면_401() throws Exception {
        mockMvc.perform(get("/api/v1/notices")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/notices/1")).andExpect(status().isUnauthorized());
        verifyNoInteractions(noticeService);
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(7L));
    }
}
