package com.example.demo.controller.group;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.dto.group.ExpenseRankResponse;
import com.example.demo.dto.group.ExpenseRankingResponse;
import com.example.demo.dto.group.GroupDailyExpenseResponse;
import com.example.demo.dto.group.GroupMemberExpenseResponse;
import com.example.demo.exception.group.GroupErrorCode;
import com.example.demo.global.config.OpenApiConfig;
import com.example.demo.global.config.SecurityConfig;
import com.example.demo.global.config.WebMvcConfig;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.security.jwt.JwtAuthenticationEntryPoint;
import com.example.demo.global.security.jwt.JwtProperties;
import com.example.demo.global.security.jwt.JwtProvider;
import com.example.demo.service.group.GroupExpenseService;
import java.time.LocalDate;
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

@WebMvcTest(controllers = GroupExpenseController.class)
@Import({SecurityConfig.class, OpenApiConfig.class, WebMvcConfig.class, JwtProvider.class,
        JwtAuthenticationEntryPoint.class})
@EnableConfigurationProperties(JwtProperties.class)
class GroupExpenseControllerTest {

    private static final long MEMBER_ID = 7L;
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 20);

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtProvider jwtProvider;

    @MockitoBean
    private GroupExpenseService groupExpenseService;

    @Test
    void 소비내역() throws Exception {
        given(groupExpenseService.getDailyExpenses(1L, MEMBER_ID, TODAY.minusDays(1), TODAY)).willReturn(List.of(
                new GroupDailyExpenseResponse(TODAY, true,
                        List.of(new GroupMemberExpenseResponse(MEMBER_ID, "뭉치", null, true, 12500, true))),
                new GroupDailyExpenseResponse(TODAY.minusDays(1), false, List.of())));

        mockMvc.perform(auth(get("/api/v1/groups/1/daily-expenses")
                        .param("from", "2026-12-19").param("to", "2026-12-20")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].date").value("2026-12-20"))
                .andExpect(jsonPath("$.data[0].isToday").value(true))
                .andExpect(jsonPath("$.data[0].members[0].memberId").value(MEMBER_ID))
                .andExpect(jsonPath("$.data[0].members[0].isMe").value(true))
                .andExpect(jsonPath("$.data[0].members[0].expense").value(12500))
                .andExpect(jsonPath("$.data[0].members[0].recorded").value(true))
                .andExpect(jsonPath("$.data[1].isToday").value(false));
    }

    @Test
    void 날짜가_없거나_형식이_틀리면_400() throws Exception {
        mockMvc.perform(auth(get("/api/v1/groups/1/daily-expenses").param("from", "2026-12-19")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("C001"));
        mockMvc.perform(auth(get("/api/v1/groups/1/daily-expenses")
                        .param("from", "2026/12/19").param("to", "2026-12-20")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("C001"));
        verifyNoInteractions(groupExpenseService);
    }

    @Test
    void 어제의_소비왕() throws Exception {
        given(groupExpenseService.getYesterdayRanking(1L, MEMBER_ID)).willReturn(new ExpenseRankingResponse(
                TODAY.minusDays(1), List.of(
                new ExpenseRankResponse(1, 8L, "친구", null, false, 30000),
                new ExpenseRankResponse(1, MEMBER_ID, "뭉치", null, true, 30000))));

        mockMvc.perform(auth(get("/api/v1/groups/1/expense-ranking/yesterday")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.date").value("2026-12-19"))
                .andExpect(jsonPath("$.data.rankings[1].rank").value(1))
                .andExpect(jsonPath("$.data.rankings[1].isMe").value(true))
                .andExpect(jsonPath("$.data.rankings[1].expense").value(30000));
    }

    @Test
    void 멤버가_아니면_403() throws Exception {
        given(groupExpenseService.getYesterdayRanking(1L, MEMBER_ID))
                .willThrow(new BusinessException(GroupErrorCode.NOT_GROUP_MEMBER));

        mockMvc.perform(auth(get("/api/v1/groups/1/expense-ranking/yesterday")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("G002"));
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(MEMBER_ID));
    }
}
