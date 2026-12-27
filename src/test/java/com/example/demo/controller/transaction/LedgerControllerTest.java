package com.example.demo.controller.transaction;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.dto.transaction.BudgetAmountResponse;
import com.example.demo.dto.transaction.BudgetResponse;
import com.example.demo.dto.transaction.MonthlyLedgerResponse;
import com.example.demo.dto.transaction.MonthlyRecapResponse;
import com.example.demo.exception.transaction.TransactionErrorCode;
import com.example.demo.global.config.OpenApiConfig;
import com.example.demo.global.config.SecurityConfig;
import com.example.demo.global.config.WebMvcConfig;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.security.jwt.JwtAuthenticationEntryPoint;
import com.example.demo.global.security.jwt.JwtProperties;
import com.example.demo.global.security.jwt.JwtProvider;
import com.example.demo.service.transaction.LedgerService;
import java.time.LocalDate;
import java.time.YearMonth;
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

@WebMvcTest(controllers = LedgerController.class)
@Import({SecurityConfig.class, OpenApiConfig.class, WebMvcConfig.class, JwtProvider.class,
        JwtAuthenticationEntryPoint.class})
@EnableConfigurationProperties(JwtProperties.class)
class LedgerControllerTest {

    private static final long MEMBER_ID = 7L;
    private static final YearMonth DEC = YearMonth.of(2026, 12);

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtProvider jwtProvider;

    @MockitoBean
    private LedgerService ledgerService;

    @Test
    void 토큰이_없으면_401() throws Exception {
        mockMvc.perform(get("/api/v1/ledger/monthly").param("yearMonth", "2026-12"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("A004"));
        verifyNoInteractions(ledgerService);
    }

    @Test
    void 월별_조회는_yearMonth를_YYYY_MM으로_받고_응답한다() throws Exception {
        given(ledgerService.getMonthly(MEMBER_ID, DEC)).willReturn(new MonthlyLedgerResponse(
                DEC, 500_000, 16_129, 460_000L, 40_000, 0,
                List.of(new MonthlyLedgerResponse.Day(LocalDate.of(2026, 12, 1), 16_130, 0, false))));

        mockMvc.perform(auth(get("/api/v1/ledger/monthly")).param("yearMonth", "2026-12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.yearMonth").value("2026-12"))
                .andExpect(jsonPath("$.data.dailyGoal").value(16_129))
                .andExpect(jsonPath("$.data.days[0].date").value("2026-12-01"))
                .andExpect(jsonPath("$.data.days[0].goalAchieved").value(false));
    }

    @Test
    void yearMonth가_없거나_형식이_틀리면_400() throws Exception {
        mockMvc.perform(auth(get("/api/v1/ledger/monthly")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("C001"));
        mockMvc.perform(auth(get("/api/v1/ledger/monthly-recap")).param("yearMonth", "2026-13"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("C001"));
    }

    @Test
    void 목표_조회() throws Exception {
        given(ledgerService.getBudget(MEMBER_ID, DEC)).willReturn(new BudgetAmountResponse(DEC, 450_000));

        mockMvc.perform(auth(get("/api/v1/ledger/budget")).param("yearMonth", "2026-12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.yearMonth").value("2026-12"))
                .andExpect(jsonPath("$.data.budgetAmount").value(450_000));
    }

    @Test
    void 목표를_정한_적이_없으면_budgetAmount는_null() throws Exception {
        given(ledgerService.getBudget(MEMBER_ID, DEC)).willReturn(new BudgetAmountResponse(DEC, null));

        mockMvc.perform(auth(get("/api/v1/ledger/budget")).param("yearMonth", "2026-12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.budgetAmount").doesNotExist());
    }

    @Test
    void 목표_조회도_토큰이_없으면_401() throws Exception {
        mockMvc.perform(get("/api/v1/ledger/budget").param("yearMonth", "2026-12"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("A004"));
        verifyNoInteractions(ledgerService);
    }

    @Test
    void 목표_조회의_yearMonth가_없거나_형식이_틀리면_400() throws Exception {
        mockMvc.perform(auth(get("/api/v1/ledger/budget")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("C001"));
        mockMvc.perform(auth(get("/api/v1/ledger/budget")).param("yearMonth", "2026-13"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("C001"));
        mockMvc.perform(auth(get("/api/v1/ledger/budget")).param("yearMonth", "2026/12"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("C001"));
        verifyNoInteractions(ledgerService);
    }

    @Test
    void 목표_설정() throws Exception {
        given(ledgerService.updateBudget(MEMBER_ID, DEC, 620_000))
                .willReturn(new BudgetResponse(DEC, 620_000, 20_000, 620_000L));

        mockMvc.perform(auth(put("/api/v1/ledger/budget")).content("{\"yearMonth\":\"2026-12\",\"budgetAmount\":620000}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.dailyGoal").value(20_000));
        verify(ledgerService).updateBudget(MEMBER_ID, DEC, 620_000);
    }

    @Test
    void 목표_금액이_음수거나_없으면_400() throws Exception {
        mockMvc.perform(auth(put("/api/v1/ledger/budget")).content("{\"yearMonth\":\"2026-12\",\"budgetAmount\":-1}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(auth(put("/api/v1/ledger/budget")).content("{\"yearMonth\":\"2026-12\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(ledgerService);
    }

    @Test
    void 지난_달_목표_변경은_400_T010() throws Exception {
        given(ledgerService.updateBudget(MEMBER_ID, YearMonth.of(2026, 11), 100_000))
                .willThrow(new BusinessException(TransactionErrorCode.PAST_MONTH_BUDGET_NOT_MODIFIABLE));

        mockMvc.perform(auth(put("/api/v1/ledger/budget")).content("{\"yearMonth\":\"2026-11\",\"budgetAmount\":100000}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("T010"));
    }

    @Test
    void 월말결산() throws Exception {
        given(ledgerService.getMonthlyRecap(MEMBER_ID, DEC)).willReturn(new MonthlyRecapResponse(
                DEC, 200_000, 0, 310_000, 110_000L, 64, 18, 16,
                List.of(new MonthlyRecapResponse.CategoryExpense(1L, "식비", "food", 100_000, 50))));

        mockMvc.perform(auth(get("/api/v1/ledger/monthly-recap")).param("yearMonth", "2026-12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.budgetUsageRate").value(64))
                .andExpect(jsonPath("$.data.topCategories[0].ratio").value(50));
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(MEMBER_ID))
                .contentType(MediaType.APPLICATION_JSON);
    }
}
