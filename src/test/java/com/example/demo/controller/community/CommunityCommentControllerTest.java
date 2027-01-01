package com.example.demo.controller.community;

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

import com.example.demo.dto.community.CommunityAuthorResponse;
import com.example.demo.dto.community.CommunityCommentMentionResponse;
import com.example.demo.dto.community.CommunityCommentCreateRequest;
import com.example.demo.dto.community.CommunityCommentListResponse;
import com.example.demo.dto.community.CommunityCommentResponse;
import com.example.demo.exception.community.CommunityErrorCode;
import com.example.demo.global.config.OpenApiConfig;
import com.example.demo.global.config.SecurityConfig;
import com.example.demo.global.config.WebMvcConfig;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.security.jwt.JwtAuthenticationEntryPoint;
import com.example.demo.global.security.jwt.JwtProperties;
import com.example.demo.global.security.jwt.JwtProvider;
import com.example.demo.service.community.CommunityCommentService;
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

@WebMvcTest(controllers = CommunityCommentController.class)
@Import({SecurityConfig.class, OpenApiConfig.class, WebMvcConfig.class, JwtProvider.class,
        JwtAuthenticationEntryPoint.class})
@EnableConfigurationProperties(JwtProperties.class)
class CommunityCommentControllerTest {

    private static final long MEMBER_ID = 7L;
    private static final LocalDateTime AT = LocalDateTime.of(2026, 12, 27, 12, 0);
    private static final CommunityCommentResponse REPLY = new CommunityCommentResponse(101L,
            new CommunityAuthorResponse(8L, "작성자", null), new CommunityCommentMentionResponse(7L, "구경꾼"), true, false,
            false, false, false, "답글", List.of(), AT, List.of());

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtProvider jwtProvider;

    @MockitoBean
    private CommunityCommentService commentService;

    @Test
    void 토큰이_없으면_401() throws Exception {
        mockMvc.perform(get("/api/v1/community/posts/1/comments"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(commentService);
    }

    @Test
    void 목록은_삭제된_댓글을_자리표시로_내려준다() throws Exception {
        given(commentService.getComments(1L, MEMBER_ID)).willReturn(new CommunityCommentListResponse(1,
                List.of(CommunityCommentResponse.deleted(100L, List.of(REPLY)))));

        mockMvc.perform(auth(get("/api/v1/community/posts/1/comments")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.commentCount").value(1))
                .andExpect(jsonPath("$.data.comments[0].isDeleted").value(true))
                .andExpect(jsonPath("$.data.comments[0].isHidden").value(false))
                .andExpect(jsonPath("$.data.comments[0].author").doesNotExist())
                .andExpect(jsonPath("$.data.comments[0].replies[0].isPostAuthor").value(true))
                .andExpect(jsonPath("$.data.comments[0].replies[0].author.communityNickname").value("작성자"));
    }

    @Test
    void 작성_요청_검증() throws Exception {
        for (String body : List.of(
                "{\"content\":\"" + "가".repeat(301) + "\"}",
                "{\"imageUrls\":[\"ftp://img\"]}",
                "{\"imageUrls\":[\"https://a\",\"https://b\",\"https://c\",\"https://d\"]}")) {
            mockMvc.perform(auth(post("/api/v1/community/posts/1/comments")).content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("C001"));
        }
        verifyNoInteractions(commentService);
    }

    @Test
    void 작성은_서비스로_전달되고_서비스_오류를_매핑한다() throws Exception {
        given(commentService.create(eq(1L), eq(MEMBER_ID), any())).willReturn(REPLY);
        mockMvc.perform(auth(post("/api/v1/community/posts/1/comments"))
                        .content("{\"content\":\"" + "가".repeat(300) + "\",\"parentId\":100}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(101));
        verify(commentService).create(1L, MEMBER_ID, new CommunityCommentCreateRequest("가".repeat(300), null, 100L));

        given(commentService.create(eq(2L), eq(MEMBER_ID), any()))
                .willThrow(new BusinessException(CommunityErrorCode.INVALID_PARENT_COMMENT));
        mockMvc.perform(auth(post("/api/v1/community/posts/2/comments")).content("{\"content\":\"a\",\"parentId\":101}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("P006"));

        given(commentService.create(eq(3L), eq(MEMBER_ID), any()))
                .willThrow(new BusinessException(CommunityErrorCode.COMMUNITY_NICKNAME_REQUIRED));
        mockMvc.perform(auth(post("/api/v1/community/posts/3/comments")).content("{\"content\":\"a\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("P003"));
    }

    @Test
    void 삭제는_작성자만() throws Exception {
        mockMvc.perform(auth(delete("/api/v1/community/posts/1/comments/100")))
                .andExpect(status().isOk());
        verify(commentService).delete(1L, 100L, MEMBER_ID);

        willThrow(new BusinessException(CommunityErrorCode.NOT_COMMENT_WRITER))
                .given(commentService).delete(1L, 101L, MEMBER_ID);
        mockMvc.perform(auth(delete("/api/v1/community/posts/1/comments/101")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("P007"));
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(MEMBER_ID))
                .contentType(MediaType.APPLICATION_JSON);
    }
}
