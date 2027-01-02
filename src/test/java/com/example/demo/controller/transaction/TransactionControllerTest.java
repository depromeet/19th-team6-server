package com.example.demo.controller.transaction;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.dto.transaction.MonthlyTransactionsResponse;
import com.example.demo.dto.transaction.RecentTransactionResponse;
import com.example.demo.dto.transaction.TransactionRequest;
import com.example.demo.dto.transaction.TransactionResponse;
import com.example.demo.entity.transaction.TransactionType;
import com.example.demo.exception.transaction.TransactionErrorCode;
import com.example.demo.global.config.OpenApiConfig;
import com.example.demo.global.config.SecurityConfig;
import com.example.demo.global.config.WebMvcConfig;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.security.jwt.JwtAuthenticationEntryPoint;
import com.example.demo.global.security.jwt.JwtProperties;
import com.example.demo.global.security.jwt.JwtProvider;
import com.example.demo.service.transaction.FavoriteService;
import com.example.demo.service.transaction.TransactionService;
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

@WebMvcTest(controllers = TransactionController.class)
@Import({SecurityConfig.class, OpenApiConfig.class, WebMvcConfig.class, JwtProvider.class,
        JwtAuthenticationEntryPoint.class})
@EnableConfigurationProperties(JwtProperties.class)
class TransactionControllerTest {

    private static final long MEMBER_ID = 7L;
    private static final LocalDate DEC_18 = LocalDate.of(2026, 12, 18);
    private static final String VALID_BODY = """
            {"type":"EXPENSE","categoryId":1,"content":"편의점","amount":3000,"date":"2026-12-18"}
            """;

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtProvider jwtProvider;

    @MockitoBean
    private TransactionService transactionService;
    @MockitoBean
    private FavoriteService favoriteService;

    @Test
    void 토큰이_없으면_401() throws Exception {
        mockMvc.perform(post("/api/v1/transactions").contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("A004"));
        verifyNoInteractions(transactionService);
    }

    @Test
    void 등록하면_토큰의_memberId로_서비스를_호출한다() throws Exception {
        given(transactionService.create(eq(MEMBER_ID), any(TransactionRequest.class))).willReturn(
                new TransactionResponse(100L, TransactionType.EXPENSE, 1L, "식비", "food", true, "편의점", 3000, DEC_18, List.of()));

        mockMvc.perform(auth(post("/api/v1/transactions")).content(VALID_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(100))
                .andExpect(jsonPath("$.data.categoryName").value("식비"))
                .andExpect(jsonPath("$.data.date").value("2026-12-18"));
        verify(transactionService).create(MEMBER_ID,
                new TransactionRequest(TransactionType.EXPENSE, 1L, "편의점", 3000, DEC_18));
    }

    @Test
    void 금액이_범위를_벗어나면_400() throws Exception {
        for (String amount : List.of("0", "100000000")) {
            mockMvc.perform(auth(post("/api/v1/transactions")).content(VALID_BODY.replace("3000", amount)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("C001"));
        }
        verifyNoInteractions(transactionService);
    }

    @Test
    void 잘못된_타입_값이면_400() throws Exception {
        mockMvc.perform(auth(post("/api/v1/transactions")).content(VALID_BODY.replace("EXPENSE", "SPEND")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("C001"));
    }

    @Test
    void 여러_건_등록은_비어있거나_20건을_넘으면_400() throws Exception {
        mockMvc.perform(auth(post("/api/v1/transactions/bulk")).content("{\"transactions\":[]}"))
                .andExpect(status().isBadRequest());

        String item = VALID_BODY.strip();
        String twentyOne = "{\"transactions\":[" + String.join(",", java.util.Collections.nCopies(21, item)) + "]}";
        mockMvc.perform(auth(post("/api/v1/transactions/bulk")).content(twentyOne))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(transactionService);
    }

    @Test
    void 여러_건_등록은_항목별로도_검증한다() throws Exception {
        String body = "{\"transactions\":[" + VALID_BODY.strip() + "," + VALID_BODY.strip().replace("편의점", "") + "]}";

        mockMvc.perform(auth(post("/api/v1/transactions/bulk")).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("C001"));
        verifyNoInteractions(transactionService);
    }

    @Test
    void 여러_건_등록() throws Exception {
        given(transactionService.createAll(eq(MEMBER_ID), anyList())).willReturn(List.of());
        String body = "{\"transactions\":[" + VALID_BODY.strip() + "," + VALID_BODY.strip() + "]}";

        mockMvc.perform(auth(post("/api/v1/transactions/bulk")).content(body))
                .andExpect(status().isOk());
    }

    @Test
    void 다른_회원의_내역을_수정하면_403() throws Exception {
        given(transactionService.update(eq(MEMBER_ID), eq(100L), any()))
                .willThrow(new BusinessException(TransactionErrorCode.TRANSACTION_ACCESS_DENIED));

        mockMvc.perform(auth(patch("/api/v1/transactions/100")).content(VALID_BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("T002"));
    }

    @Test
    void 수정의_groupIds는_생략하면_null_빈_배열이면_빈_목록으로_넘긴다() throws Exception {
        mockMvc.perform(auth(patch("/api/v1/transactions/100")).content(VALID_BODY))
                .andExpect(status().isOk());
        verify(transactionService).update(eq(MEMBER_ID), eq(100L),
                argThat(request -> request != null && request.groupIds() == null));

        String withEmpty = VALID_BODY.strip().replace("}", ",\"groupIds\":[]}");
        mockMvc.perform(auth(patch("/api/v1/transactions/101")).content(withEmpty))
                .andExpect(status().isOk());
        verify(transactionService).update(eq(MEMBER_ID), eq(101L),
                argThat(request -> request != null && request.groupIds() != null && request.groupIds().isEmpty()));
    }

    @Test
    void 삭제() throws Exception {
        mockMvc.perform(auth(delete("/api/v1/transactions/100")))
                .andExpect(status().isOk());
        verify(transactionService).delete(MEMBER_ID, 100L);
    }

    @Test
    void 월별_조회() throws Exception {
        YearMonth december = YearMonth.of(2026, 12);
        given(transactionService.getMonthly(MEMBER_ID, december))
                .willReturn(new MonthlyTransactionsResponse(december, 8000, 0, List.of()));

        mockMvc.perform(auth(get("/api/v1/transactions")).param("year", "2026").param("month", "12"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalExpense").value(8000));
    }

    @Test
    void year나_month가_없거나_범위를_벗어나면_400() throws Exception {
        mockMvc.perform(auth(get("/api/v1/transactions")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("C001"));
        mockMvc.perform(auth(get("/api/v1/transactions")).param("year", "2026").param("month", "13"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("C001"));
    }

    @Test
    void 즐겨찾기로_거래_내역_기록() throws Exception {
        given(favoriteService.record(MEMBER_ID, 50L)).willReturn(
                new TransactionResponse(200L, TransactionType.EXPENSE, 1L, "식비", "food", true, "학식", 5500, DEC_18, List.of()));

        mockMvc.perform(auth(post("/api/v1/transactions/from-favorite/50")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(200))
                .andExpect(jsonPath("$.data.date").value("2026-12-18"));
        verify(favoriteService).record(MEMBER_ID, 50L);
    }

    @Test
    void 다른_회원의_즐겨찾기로_기록하면_403_T008() throws Exception {
        given(favoriteService.record(MEMBER_ID, 50L))
                .willThrow(new BusinessException(TransactionErrorCode.FAVORITE_ACCESS_DENIED));

        mockMvc.perform(auth(post("/api/v1/transactions/from-favorite/50")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("T008"));
    }

    @Test
    void 이전_소비내역은_limit_을_생략하면_14개로_조회한다() throws Exception {
        given(transactionService.getRecent(MEMBER_ID, 1L, 14))
                .willReturn(List.of(new RecentTransactionResponse(42L, "학식", 5500, DEC_18)));

        mockMvc.perform(auth(get("/api/v1/transactions/recent")).param("categoryId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(42))
                .andExpect(jsonPath("$.data[0].content").value("학식"))
                .andExpect(jsonPath("$.data[0].amount").value(5500))
                .andExpect(jsonPath("$.data[0].lastUsedDate").value("2026-12-18"));

        mockMvc.perform(auth(get("/api/v1/transactions/recent")).param("categoryId", "1").param("limit", "3"))
                .andExpect(status().isOk());
        verify(transactionService).getRecent(MEMBER_ID, 1L, 3);
    }

    @Test
    void 이전_소비내역은_categoryId_가_없으면_400_남의_카테고리면_403() throws Exception {
        mockMvc.perform(auth(get("/api/v1/transactions/recent")))
                .andExpect(status().isBadRequest());

        given(transactionService.getRecent(MEMBER_ID, 2L, 14))
                .willThrow(new BusinessException(TransactionErrorCode.CATEGORY_ACCESS_DENIED));
        mockMvc.perform(auth(get("/api/v1/transactions/recent")).param("categoryId", "2"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("T004"));
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(MEMBER_ID))
                .contentType(MediaType.APPLICATION_JSON);
    }
}
