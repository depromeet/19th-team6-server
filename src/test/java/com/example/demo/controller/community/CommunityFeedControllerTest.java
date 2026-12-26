package com.example.demo.controller.community;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.dto.community.CommunityFeedItemResponse;
import com.example.demo.dto.community.CommunityFeedResponse;
import com.example.demo.dto.community.CommunityFeedTab;
import com.example.demo.dto.community.CommunityPostListResponse;
import com.example.demo.dto.community.CommunityPostSummaryResponse;
import com.example.demo.dto.community.CommunityShouldIBuySummaryResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyState;
import com.example.demo.entity.community.CommunityTopic;
import com.example.demo.entity.shouldibuy.ShouldIBuyType;
import com.example.demo.global.config.OpenApiConfig;
import com.example.demo.global.config.SecurityConfig;
import com.example.demo.global.config.WebMvcConfig;
import com.example.demo.global.security.jwt.JwtAuthenticationEntryPoint;
import com.example.demo.global.security.jwt.JwtProperties;
import com.example.demo.global.security.jwt.JwtProvider;
import com.example.demo.service.community.CommunityFeedService;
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

@WebMvcTest(controllers = CommunityFeedController.class)
@Import({SecurityConfig.class, OpenApiConfig.class, WebMvcConfig.class, JwtProvider.class,
        JwtAuthenticationEntryPoint.class})
@EnableConfigurationProperties(JwtProperties.class)
class CommunityFeedControllerTest {

    private static final long MEMBER_ID = 7L;
    private static final LocalDateTime AT = LocalDateTime.of(2026, 12, 27, 12, 0);
    private static final CommunityPostSummaryResponse POST = new CommunityPostSummaryResponse(1L,
            CommunityTopic.FREE, "제목", "미리보기", null, 0, 3, AT);

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtProvider jwtProvider;

    @MockitoBean
    private CommunityFeedService feedService;

    @Test
    void 피드는_기본_ALL_20개이고_항목마다_type을_준다() throws Exception {
        given(feedService.getFeed(MEMBER_ID, CommunityFeedTab.ALL, null, 20)).willReturn(new CommunityFeedResponse(List.of(
                CommunityFeedItemResponse.of(new CommunityShouldIBuySummaryResponse(5L, ShouldIBuyType.CHOICE,
                        "뭐 살까", ShouldIBuyState.DECIDED, "https://img/p", 1, AT)),
                CommunityFeedItemResponse.of(POST)), true, "next"));

        mockMvc.perform(auth(get("/api/v1/community/feed")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].type").value("SHOULD_I_BUY"))
                .andExpect(jsonPath("$.data.items[0].shouldIBuy.status").value("DECIDED"))
                .andExpect(jsonPath("$.data.items[1].type").value("POST"))
                .andExpect(jsonPath("$.data.items[1].post.commentCount").value(3))
                .andExpect(jsonPath("$.data.hasNext").value(true))
                .andExpect(jsonPath("$.data.nextCursor").value("next"));
    }

    @Test
    void 피드_탭과_커서를_넘긴다() throws Exception {
        given(feedService.getFeed(MEMBER_ID, CommunityFeedTab.WHAT_TO_BUY, "abc", 10))
                .willReturn(new CommunityFeedResponse(List.of(), false, null));

        mockMvc.perform(auth(get("/api/v1/community/feed?tab=WHAT_TO_BUY&cursor=abc&size=10")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasNext").value(false));
    }

    @Test
    void 잘못된_탭은_400() throws Exception {
        mockMvc.perform(auth(get("/api/v1/community/feed?tab=NEWS")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("C001"));
        mockMvc.perform(auth(get("/api/v1/community/search")))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(feedService);
    }

    @Test
    void 검색과_내_커뮤니티() throws Exception {
        CommunityPostListResponse list = new CommunityPostListResponse(List.of(POST), false, null);
        given(feedService.search(MEMBER_ID, "장보기", null, 20)).willReturn(list);
        given(feedService.getMyPosts(MEMBER_ID, null, 20)).willReturn(list);
        given(feedService.getMyBookmarks(MEMBER_ID, "c", 20)).willReturn(list);
        given(feedService.getMyCommentedPosts(MEMBER_ID, null, 20)).willReturn(list);

        for (String url : List.of("/api/v1/community/search?q=장보기", "/api/v1/members/me/community/posts",
                "/api/v1/members/me/community/bookmarks?cursor=c", "/api/v1/members/me/community/commented-posts")) {
            mockMvc.perform(auth(get(url)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.items[0].id").value(1))
                    .andExpect(jsonPath("$.data.items[0].contentPreview").value("미리보기"));
        }
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(MEMBER_ID));
    }
}
