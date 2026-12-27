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
}
