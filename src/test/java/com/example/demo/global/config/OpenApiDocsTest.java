package com.example.demo.global.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Swagger 문서가 만들어지고, 토큰에서 주입하는 @LoginMember memberId 는 요청 파라미터로 노출되지 않는지 확인한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class OpenApiDocsTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void 가계부_API_문서에_memberId_파라미터가_노출되지_않는다() throws Exception {
        String docs = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(docs).contains("/api/v1/transactions", "/api/v1/categories", "/api/v1/ledger/monthly",
                "/api/v1/ledger/budget",
                "/api/v1/transactions/from-favorite/{favoriteId}");
        assertThat(docs).doesNotContain("\"name\":\"memberId\"");
        assertThat(docs).contains("\"name\":\"yearMonth\"");
    }

    @Test
    void 시각_필드_예시는_오프셋_형식이다() throws Exception {
        String docs = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(docs).contains("\"example\":\"2027-01-20T04:48:05+09:00\"",
                "\"example\":\"2026-12-25T12:05:00+09:00\"");
        assertThat(docs).doesNotContain("\"example\":\"2026-12-25T12:05:00\"");
    }
}
