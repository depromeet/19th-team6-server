package com.example.demo.controller.stats;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.dto.stats.CategoryStatsResponse;
import com.example.demo.dto.stats.MonthlyStatsResponse;
import com.example.demo.dto.stats.ShouldIBuyStatsResponse;
import com.example.demo.exception.stats.StatsErrorCode;
import com.example.demo.exception.transaction.TransactionErrorCode;
import com.example.demo.global.config.OpenApiConfig;
import com.example.demo.global.config.SecurityConfig;
import com.example.demo.global.config.WebMvcConfig;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.security.jwt.JwtAuthenticationEntryPoint;
import com.example.demo.global.security.jwt.JwtProperties;
import com.example.demo.global.security.jwt.JwtProvider;
import com.example.demo.service.stats.StatsService;
import java.time.LocalDateTime;
import java.time.YearMonth;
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

@WebMvcTest(controllers = StatsController.class)
@Import({SecurityConfig.class, OpenApiConfig.class, WebMvcConfig.class, JwtProvider.class,
        JwtAuthenticationEntryPoint.class})
@EnableConfigurationProperties(JwtProperties.class)
class StatsControllerTest {

    private static final long MEMBER_ID = 7L;
    private static final YearMonth DEC = YearMonth.of(2026, 12);

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtProvider jwtProvider;

    @MockitoBean
    private StatsService statsService;

    @Test
    void 토큰이_없으면_401() throws Exception {
        mockMvc.perform(get("/api/v1/stats/monthly").param("yearMonth", "2026-12"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(statsService);
    }

    @Test
    void 월간_통계() throws Exception {
        given(statsService.getMonthly(MEMBER_ID, DEC)).willReturn(new MonthlyStatsResponse(DEC, 40_000, 3_000,
                List.of(new MonthlyStatsResponse.CategoryAmount(1L, "식비", "food", 30_000, 75))));

        mockMvc.perform(auth(get("/api/v1/stats/monthly")).param("yearMonth", "2026-12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.yearMonth").value("2026-12"))
                .andExpect(jsonPath("$.data.comparedToLastMonth").value(3_000))
                .andExpect(jsonPath("$.data.categories[0].ratio").value(75));
    }

    @Test
    void 미래_달이면_400() throws Exception {
        YearMonth next = YearMonth.of(2027, 1);
        given(statsService.getMonthly(MEMBER_ID, next))
                .willThrow(new BusinessException(StatsErrorCode.FUTURE_MONTH_NOT_ALLOWED));

        mockMvc.perform(auth(get("/api/v1/stats/monthly")).param("yearMonth", "2027-01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ST001"));
    }

    @Test
    void 살까말까_통계는_목표가_없으면_savedDays_null() throws Exception {
        given(statsService.getShouldIBuy(MEMBER_ID, DEC)).willReturn(new ShouldIBuyStatsResponse(DEC, 359_000, null,
                1, 0, List.of(new ShouldIBuyStatsResponse.Item(3L, "에어팟", null, null, 359_000,
                LocalDateTime.of(2026, 12, 10, 9, 0)))));

        mockMvc.perform(auth(get("/api/v1/stats/should-i-buy")).param("yearMonth", "2026-12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.savedDays").doesNotExist())
                .andExpect(jsonPath("$.data.items[0].shouldIBuyId").value(3));
    }

    @Test
    void 카테고리_상세와_남의_카테고리_404() throws Exception {
        given(statsService.getCategory(MEMBER_ID, 1L, DEC)).willReturn(new CategoryStatsResponse(DEC, 1L, "식비",
                "food", 9_000, 60, -3_000, List.of(new CategoryStatsResponse.MonthAmount(DEC, 9_000)), 1_500,
                List.of()));
        given(statsService.getCategory(MEMBER_ID, 2L, DEC))
                .willThrow(new BusinessException(TransactionErrorCode.CATEGORY_NOT_FOUND));

        mockMvc.perform(auth(get("/api/v1/stats/categories/1")).param("yearMonth", "2026-12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.recentMonths[0].yearMonth").value("2026-12"))
                .andExpect(jsonPath("$.data.average").value(1_500));
        mockMvc.perform(auth(get("/api/v1/stats/categories/2")).param("yearMonth", "2026-12"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("T003"));
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(MEMBER_ID));
    }
}
