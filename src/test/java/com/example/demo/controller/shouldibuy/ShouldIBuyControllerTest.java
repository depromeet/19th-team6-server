package com.example.demo.controller.shouldibuy;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.dto.shouldibuy.DecisionOutcome;
import com.example.demo.dto.shouldibuy.DecisionRequest;
import com.example.demo.dto.shouldibuy.GroupShouldIBuyFilter;
import com.example.demo.dto.shouldibuy.ShouldIBuyCreateRequest;
import com.example.demo.dto.shouldibuy.ShouldIBuyDuration;
import com.example.demo.dto.shouldibuy.ShouldIBuyHistoryResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyProductRequest;
import com.example.demo.entity.shouldibuy.ShouldIBuyType;
import com.example.demo.dto.shouldibuy.ShouldIBuyListResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyResultBannerResponse;
import com.example.demo.dto.shouldibuy.VoteChoice;
import com.example.demo.dto.shouldibuy.VoteRequest;
import com.example.demo.exception.shouldibuy.ShouldIBuyErrorCode;
import com.example.demo.global.config.OpenApiConfig;
import com.example.demo.global.config.SecurityConfig;
import com.example.demo.global.config.WebMvcConfig;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.security.jwt.JwtAuthenticationEntryPoint;
import com.example.demo.global.security.jwt.JwtProperties;
import com.example.demo.global.security.jwt.JwtProvider;
import com.example.demo.service.shouldibuy.ShouldIBuyService;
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

@WebMvcTest(controllers = ShouldIBuyController.class)
@Import({SecurityConfig.class, OpenApiConfig.class, WebMvcConfig.class, JwtProvider.class,
        JwtAuthenticationEntryPoint.class})
@EnableConfigurationProperties(JwtProperties.class)
class ShouldIBuyControllerTest {

    private static final long MEMBER_ID = 7L;

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtProvider jwtProvider;

    @MockitoBean
    private ShouldIBuyService shouldIBuyService;

    @Test
    void 토큰이_없으면_401() throws Exception {
        mockMvc.perform(get("/api/v1/should-i-buys"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(shouldIBuyService);
    }

    @Test
    void 링크와_사진은_http_s_URL만_500자까지() throws Exception {
        for (String body : List.of(
                createBody("\"ftp://shop.example.com\"", "[]"),
                createBody("\"javascript:alert(1)\"", "[]"),
                createBody("\"https://" + "a".repeat(500) + "\"", "[]"),
                createBody("null", "[\"data:image/png;base64,AAAA\"]"),
                createBody("null", "[\"https://a\",\"https://b\",\"https://c\",\"https://d\"]"))) {
            mockMvc.perform(auth(post("/api/v1/should-i-buys")).content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("C001"));
        }
        verifyNoInteractions(shouldIBuyService);
    }

    @Test
    void 제목_그룹_기간_검증() throws Exception {
        String tooLongTitle = """
                {"type":"BUY_OR_NOT","title":"%s","products":[{"price":1000}],"groupIds":[1],"duration":"H24"}
                """.formatted("가".repeat(31));
        String noGroups = """
                {"type":"BUY_OR_NOT","title":"제목","products":[{"price":1000}],"groupIds":[],"duration":"H24"}
                """;
        String badDuration = """
                {"type":"BUY_OR_NOT","title":"제목","products":[{"price":1000}],"groupIds":[1],"duration":"H1"}
                """;
        for (String body : List.of(tooLongTitle, noGroups, badDuration)) {
            mockMvc.perform(auth(post("/api/v1/should-i-buys")).content(body))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(shouldIBuyService);
    }

    @Test
    void 올바른_작성_요청은_서비스로_전달된다() throws Exception {
        mockMvc.perform(auth(post("/api/v1/should-i-buys"))
                        .content(createBody("\"https://shop.example.com/item?id=1\"", "[\"http://img.example.com/1.png\"]")))
                .andExpect(status().isOk());
        verify(shouldIBuyService).create(eq(MEMBER_ID), any());
    }

    @Test
    void 목록은_그룹_탭과_내_글_탭을_한_번에_준다() throws Exception {
        given(shouldIBuyService.getList(MEMBER_ID))
                .willReturn(new ShouldIBuyListResponse(2, 1, List.of(), List.of()));

        mockMvc.perform(auth(get("/api/v1/should-i-buys")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.groupCount").value(2))
                .andExpect(jsonPath("$.data.mineCount").value(1))
                .andExpect(jsonPath("$.data.groupItems").isArray())
                .andExpect(jsonPath("$.data.mineItems").isArray());
        verify(shouldIBuyService).getList(MEMBER_ID);
    }

    @Test
    void 홈_결과_배너() throws Exception {
        given(shouldIBuyService.getResultBanners(MEMBER_ID)).willReturn(List.of(new ShouldIBuyResultBannerResponse(
                12L, ShouldIBuyType.CHOICE, "감귤 철이긴가...", java.time.LocalDateTime.of(2027, 1, 1, 9, 0))));

        mockMvc.perform(auth(get("/api/v1/should-i-buys/result-banners")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].shouldIBuyId").value(12))
                .andExpect(jsonPath("$.data[0].type").value("CHOICE"))
                .andExpect(jsonPath("$.data[0].title").value("감귤 철이긴가..."))
                .andExpect(jsonPath("$.data[0].closedAt").value("2027-01-01T09:00:00+09:00"));
        verify(shouldIBuyService).getResultBanners(MEMBER_ID);

        mockMvc.perform(get("/api/v1/should-i-buys/result-banners")).andExpect(status().isUnauthorized());
    }

    @Test
    void 결정_대기와_그룹_목록_경로() throws Exception {
        mockMvc.perform(auth(get("/api/v1/should-i-buys/pending-decisions")))
                .andExpect(status().isOk());
        verify(shouldIBuyService).getPendingDecisions(MEMBER_ID);

        mockMvc.perform(auth(get("/api/v1/groups/3/should-i-buys").param("filter", "CLOSED")))
                .andExpect(status().isOk());
        verify(shouldIBuyService).getGroupList(3L, MEMBER_ID, GroupShouldIBuyFilter.CLOSED);
    }

    @Test
    void 투표와_취소() throws Exception {
        mockMvc.perform(auth(put("/api/v1/should-i-buys/1/vote")).content("{\"type\":\"PRODUCT\",\"productId\":10}"))
                .andExpect(status().isOk());
        verify(shouldIBuyService).vote(1L, MEMBER_ID, new VoteRequest(VoteChoice.PRODUCT, 10L));

        mockMvc.perform(auth(delete("/api/v1/should-i-buys/1/vote")))
                .andExpect(status().isOk());
        verify(shouldIBuyService).cancelVote(1L, MEMBER_ID);

        mockMvc.perform(auth(put("/api/v1/should-i-buys/1/vote")).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void 마감된_글에_투표하면_409() throws Exception {
        given(shouldIBuyService.vote(eq(1L), eq(MEMBER_ID), any()))
                .willThrow(new BusinessException(ShouldIBuyErrorCode.VOTE_CLOSED));

        mockMvc.perform(auth(put("/api/v1/should-i-buys/1/vote")).content("{\"type\":\"BUY\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("S005"));
    }

    @Test
    void 결정_한마디는_100자까지() throws Exception {
        mockMvc.perform(auth(post("/api/v1/should-i-buys/1/decision"))
                        .content("{\"outcome\":\"BOUGHT\",\"message\":\"" + "가".repeat(101) + "\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(auth(post("/api/v1/should-i-buys/1/decision"))
                        .content("{\"outcome\":\"NOT_BOUGHT\",\"message\":\"고마워\"}"))
                .andExpect(status().isOk());
        verify(shouldIBuyService).decide(1L, MEMBER_ID, new DecisionRequest(DecisionOutcome.NOT_BOUGHT, null, "고마워"));
    }

    @Test
    void 수정_요청의_상품_링크도_URL_검증() throws Exception {
        String body = """
                {"title":"제목","products":[{"productId":10,"price":1000,"linkUrl":"ftp://x"}],"groupIds":[1]}
                """;
        mockMvc.perform(auth(patch("/api/v1/should-i-buys/1")).content(body))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(shouldIBuyService);
    }

    @Test
    void 그룹_없이_커뮤니티에만_올리는_요청은_통과하고_둘_다_없으면_400() throws Exception {
        String communityOnly = """
                {"type":"BUY_OR_NOT","title":"제목","products":[{"price":1000}],"groupIds":[],"duration":"H24","community":true}
                """;
        mockMvc.perform(auth(post("/api/v1/should-i-buys")).content(communityOnly))
                .andExpect(status().isOk());
        verify(shouldIBuyService).create(MEMBER_ID, new ShouldIBuyCreateRequest(ShouldIBuyType.BUY_OR_NOT, "제목", null,
                List.of(new ShouldIBuyProductRequest(null, 1000, null, null)), List.of(), ShouldIBuyDuration.H24, true));

        for (String body : List.of(
                "{\"type\":\"BUY_OR_NOT\",\"title\":\"제목\",\"products\":[{\"price\":1000}],\"duration\":\"H24\",\"community\":false}",
                "{\"type\":\"BUY_OR_NOT\",\"title\":\"제목\",\"products\":[{\"price\":1000}],\"duration\":\"H24\"}")) {
            mockMvc.perform(auth(post("/api/v1/should-i-buys")).content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("C001"));
        }
        mockMvc.perform(auth(patch("/api/v1/should-i-buys/1"))
                        .content("{\"title\":\"제목\",\"products\":[{\"productId\":10,\"price\":1000}],\"groupIds\":[],\"community\":false}"))
                .andExpect(status().isBadRequest());
        // 수정에서 community 를 생략하면 기존 값을 따르므로 DTO 에서는 막지 않는다 (서비스가 판단)
        mockMvc.perform(auth(patch("/api/v1/should-i-buys/1"))
                        .content("{\"title\":\"제목\",\"products\":[{\"productId\":10,\"price\":1000}],\"groupIds\":[]}"))
                .andExpect(status().isOk());
    }

    @Test
    void 내_살까말까_기록() throws Exception {
        given(shouldIBuyService.getMyHistory(MEMBER_ID, "c", 5))
                .willReturn(new ShouldIBuyHistoryResponse(List.of(), true, "next"));

        mockMvc.perform(auth(get("/api/v1/members/me/should-i-buys?cursor=c&size=5")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasNext").value(true))
                .andExpect(jsonPath("$.data.nextCursor").value("next"));
    }

    private static String createBody(String linkUrl, String imageUrls) {
        return """
                {"type":"BUY_OR_NOT","title":"에어팟 살까","products":[{"name":null,"price":1000,"linkUrl":%s,"imageUrls":%s}],
                 "groupIds":[1],"duration":"H24"}
                """.formatted(linkUrl, imageUrls);
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(MEMBER_ID))
                .contentType(MediaType.APPLICATION_JSON);
    }
}
