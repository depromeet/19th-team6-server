package com.example.demo.controller.community;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.dto.community.CommunityAuthorResponse;
import com.example.demo.dto.community.CommunityPostDetailResponse;
import com.example.demo.dto.community.CommunityPostRequest;
import com.example.demo.entity.community.CommunityTopic;
import com.example.demo.exception.community.CommunityErrorCode;
import com.example.demo.global.config.OpenApiConfig;
import com.example.demo.global.config.SecurityConfig;
import com.example.demo.global.config.WebMvcConfig;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.security.jwt.JwtAuthenticationEntryPoint;
import com.example.demo.global.security.jwt.JwtProperties;
import com.example.demo.global.security.jwt.JwtProvider;
import com.example.demo.service.community.CommunityPostService;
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

@WebMvcTest(controllers = CommunityPostController.class)
@Import({SecurityConfig.class, OpenApiConfig.class, WebMvcConfig.class, JwtProvider.class,
        JwtAuthenticationEntryPoint.class})
@EnableConfigurationProperties(JwtProperties.class)
class CommunityPostControllerTest {

    private static final long MEMBER_ID = 7L;
    private static final CommunityPostDetailResponse DETAIL = new CommunityPostDetailResponse(1L,
            new CommunityAuthorResponse(MEMBER_ID, "절약왕", null), true, CommunityTopic.SAVING_TIP, "제목", "내용",
            List.of("https://img/1"), 2, false, LocalDateTime.of(2026, 12, 27, 12, 0));

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtProvider jwtProvider;

    @MockitoBean
    private CommunityPostService postService;

    @Test
    void 토큰이_없으면_401() throws Exception {
        mockMvc.perform(get("/api/v1/community/posts/1"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(postService);
    }

    @Test
    void 작성은_서비스로_전달되고_상세를_돌려준다() throws Exception {
        given(postService.create(eq(MEMBER_ID), any())).willReturn(DETAIL);

        mockMvc.perform(auth(post("/api/v1/community/posts")).content("""
                        {"topic":"SAVING_TIP","title":"제목","content":"내용","imageUrls":["https://img/1"]}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.author.communityNickname").value("절약왕"))
                .andExpect(jsonPath("$.data.isMine").value(true))
                .andExpect(jsonPath("$.data.isBookmarked").value(false))
                .andExpect(jsonPath("$.data.commentCount").value(2))
                .andExpect(jsonPath("$.data.createdAt").value("2026-12-27T12:00:00+09:00"));
        verify(postService).create(MEMBER_ID,
                new CommunityPostRequest(CommunityTopic.SAVING_TIP, "제목", "내용", List.of("https://img/1")));
    }

    @Test
    void 작성_요청_검증() throws Exception {
        for (String body : List.of(
                "{\"title\":\"제목\",\"content\":\"내용\"}",
                "{\"topic\":\"NEWS\",\"title\":\"제목\",\"content\":\"내용\"}",
                "{\"topic\":\"FREE\",\"title\":\" \",\"content\":\"내용\"}",
                "{\"topic\":\"FREE\",\"title\":\"" + "가".repeat(41) + "\",\"content\":\"내용\"}",
                "{\"topic\":\"FREE\",\"title\":\"제목\",\"content\":\"\"}",
                "{\"topic\":\"FREE\",\"title\":\"제목\",\"content\":\"" + "가".repeat(1001) + "\"}",
                "{\"topic\":\"FREE\",\"title\":\"제목\",\"content\":\"내용\",\"imageUrls\":[\"ftp://img\"]}",
                "{\"topic\":\"FREE\",\"title\":\"제목\",\"content\":\"내용\",\"imageUrls\":"
                        + "[\"https://a\",\"https://b\",\"https://c\",\"https://d\"]}")) {
            mockMvc.perform(auth(post("/api/v1/community/posts")).content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("C001"));
        }
        verifyNoInteractions(postService);
    }

    @Test
    void 제목_40자_내용_1000자_사진_3장은_허용() throws Exception {
        given(postService.create(eq(MEMBER_ID), any())).willReturn(DETAIL);

        mockMvc.perform(auth(post("/api/v1/community/posts")).content(
                        "{\"topic\":\"FREE\",\"title\":\"" + "가".repeat(40) + "\",\"content\":\"" + "가".repeat(1000)
                                + "\",\"imageUrls\":[\"https://a\",\"https://b\",\"https://c\"]}"))
                .andExpect(status().isOk());
    }

    @Test
    void 닉네임이_없으면_409() throws Exception {
        given(postService.create(eq(MEMBER_ID), any()))
                .willThrow(new BusinessException(CommunityErrorCode.COMMUNITY_NICKNAME_REQUIRED));

        mockMvc.perform(auth(post("/api/v1/community/posts"))
                        .content("{\"topic\":\"FREE\",\"title\":\"제목\",\"content\":\"내용\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("P003"));
    }

    @Test
    void 남의_글_수정_삭제는_403() throws Exception {
        given(postService.update(eq(1L), eq(MEMBER_ID), any()))
                .willThrow(new BusinessException(CommunityErrorCode.NOT_POST_AUTHOR));
        willThrow(new BusinessException(CommunityErrorCode.NOT_POST_AUTHOR)).given(postService).delete(1L, MEMBER_ID);

        mockMvc.perform(auth(patch("/api/v1/community/posts/1"))
                        .content("{\"topic\":\"FREE\",\"title\":\"제목\",\"content\":\"내용\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("P002"));
        mockMvc.perform(auth(delete("/api/v1/community/posts/1")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("P002"));
    }

    @Test
    void 없는_글은_404() throws Exception {
        given(postService.getDetail(9L, MEMBER_ID)).willThrow(new BusinessException(CommunityErrorCode.POST_NOT_FOUND));

        mockMvc.perform(auth(get("/api/v1/community/posts/9")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("P001"));
    }

    @Test
    void 북마크_추가_해제() throws Exception {
        mockMvc.perform(auth(put("/api/v1/community/posts/1/bookmark")))
                .andExpect(status().isOk());
        mockMvc.perform(auth(delete("/api/v1/community/posts/1/bookmark")))
                .andExpect(status().isOk());
        verify(postService).bookmark(1L, MEMBER_ID);
        verify(postService).unbookmark(1L, MEMBER_ID);
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(MEMBER_ID))
                .contentType(MediaType.APPLICATION_JSON);
    }
}
