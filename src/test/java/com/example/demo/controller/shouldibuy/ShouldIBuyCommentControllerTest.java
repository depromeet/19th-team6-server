package com.example.demo.controller.shouldibuy;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.dto.shouldibuy.CommentCreateRequest;
import com.example.demo.dto.shouldibuy.CommentListResponse;
import com.example.demo.dto.shouldibuy.CommentResponse;
import com.example.demo.entity.shouldibuy.CommentVisibility;
import com.example.demo.exception.shouldibuy.ShouldIBuyErrorCode;
import com.example.demo.global.config.OpenApiConfig;
import com.example.demo.global.config.SecurityConfig;
import com.example.demo.global.config.WebMvcConfig;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.security.jwt.JwtAuthenticationEntryPoint;
import com.example.demo.global.security.jwt.JwtProperties;
import com.example.demo.global.security.jwt.JwtProvider;
import com.example.demo.service.shouldibuy.ShouldIBuyCommentService;
import java.time.LocalDateTime;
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

@WebMvcTest(controllers = ShouldIBuyCommentController.class)
@Import({SecurityConfig.class, OpenApiConfig.class, WebMvcConfig.class, JwtProvider.class,
        JwtAuthenticationEntryPoint.class})
@EnableConfigurationProperties(JwtProperties.class)
class ShouldIBuyCommentControllerTest {

    private static final long MEMBER_ID = 7L;
    private static final CommentResponse PRIVATE = new CommentResponse(100L, null, null, false, false, List.of(), null, false,
            CommentVisibility.MEMBERS_ONLY, true, false, false, null, List.of(), LocalDateTime.of(2026, 12, 18, 12, 0), List.of());

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtProvider jwtProvider;

    @MockitoBean
    private ShouldIBuyCommentService commentService;

    @Test
    void 토큰이_없으면_401() throws Exception {
        mockMvc.perform(get("/api/v1/should-i-buys/1/comments"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(commentService);
    }

    @Test
    void 목록은_가려진_댓글을_isPrivate으로_내려준다() throws Exception {
        given(commentService.getComments(1L, MEMBER_ID)).willReturn(new CommentListResponse(1, List.of(PRIVATE)));

        mockMvc.perform(auth(get("/api/v1/should-i-buys/1/comments")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.commentCount").value(1))
                .andExpect(jsonPath("$.data.comments[0].isPrivate").value(true))
                .andExpect(jsonPath("$.data.comments[0].author").doesNotExist())
                .andExpect(jsonPath("$.data.comments[0].content").doesNotExist())
                .andExpect(jsonPath("$.data.comments[0].isPostAuthor").value(false));
    }

    @Test
    void 작성_요청_검증() throws Exception {
        for (String body : List.of(
                "{\"content\":\"" + "가".repeat(501) + "\",\"visibility\":\"ALL\"}",
                "{\"content\":\"좋아\"}",
                "{\"content\":\"좋아\",\"visibility\":\"FRIENDS\"}",
                "{\"imageUrls\":[\"ftp://img\"],\"visibility\":\"ALL\"}",
                "{\"imageUrls\":[\"https://a\",\"https://b\",\"https://c\",\"https://d\"],\"visibility\":\"ALL\"}")) {
            mockMvc.perform(auth(post("/api/v1/should-i-buys/1/comments")).content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("C001"));
        }
        verifyNoInteractions(commentService);
    }

    @Test
    void 답글_작성은_서비스로_전달되고_제한은_400() throws Exception {
        given(commentService.create(eq(1L), eq(MEMBER_ID), any())).willReturn(PRIVATE);

        mockMvc.perform(auth(post("/api/v1/should-i-buys/1/comments"))
                        .content("{\"content\":\"답글\",\"visibility\":\"MEMBERS_ONLY\",\"parentId\":100}"))
                .andExpect(status().isOk());
        verify(commentService).create(1L, MEMBER_ID,
                new CommentCreateRequest("답글", null, CommentVisibility.MEMBERS_ONLY, 100L));

        given(commentService.create(eq(2L), eq(MEMBER_ID), any()))
                .willThrow(new BusinessException(ShouldIBuyErrorCode.INVALID_PARENT_COMMENT));
        mockMvc.perform(auth(post("/api/v1/should-i-buys/2/comments"))
                        .content("{\"content\":\"답글의 답글\",\"visibility\":\"ALL\",\"parentId\":101}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("S014"));
    }

    @Test
    void 삭제는_본인만() throws Exception {
        mockMvc.perform(auth(delete("/api/v1/should-i-buys/1/comments/100")))
                .andExpect(status().isOk());
        verify(commentService).delete(1L, 100L, MEMBER_ID);

        willThrow(new BusinessException(ShouldIBuyErrorCode.NOT_COMMENT_WRITER))
                .given(commentService).delete(1L, 101L, MEMBER_ID);
        mockMvc.perform(auth(delete("/api/v1/should-i-buys/1/comments/101")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("S015"));
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(MEMBER_ID))
                .contentType(MediaType.APPLICATION_JSON);
    }
}
