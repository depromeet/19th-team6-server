package com.example.demo;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.Provider;
import com.example.demo.global.security.jwt.JwtProvider;
import com.example.demo.repository.member.MemberRepository;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 시큐리티 필터 체인(JWT 인증) + 실제 DB까지 전부 거쳐서 카테고리·거래 API 가
 * end-to-end 로 동작하는지 검증한다. 카카오/애플 로그인은 외부 API를 실제로 호출하게 되므로
 * (별도 모킹 인프라 없음, {@link com.example.demo.controller.auth.AuthControllerTest} 참고)
 * 이 테스트에서는 다루지 않는다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private MemberRepository memberRepository;
    @Autowired
    private JwtProvider jwtProvider;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private ObjectMapper objectMapper;

    private Long memberId;
    private String accessToken;

    @BeforeEach
    void setUp() {
        memberId = memberRepository.save(
                Member.create(Provider.KAKAO, "integration-test-" + System.nanoTime(), "통합테스터", null)
        ).getId();
        accessToken = jwtProvider.createAccessToken(memberId);
    }

    @AfterEach
    void tearDown() {
        jdbcTemplate.update("delete from transactions where member_id = ?", memberId);
        jdbcTemplate.update("delete from daily_summary where member_id = ?", memberId);
        jdbcTemplate.update("delete from monthly_summary where member_id = ?", memberId);
        jdbcTemplate.update("delete from transaction_category where member_id = ?", memberId);
        jdbcTemplate.update("delete from member where id = ?", memberId);
    }

    @Test
    void 카테고리_거래_등록부터_월별_합계_조회까지_전체_흐름이_정상_동작한다() throws Exception {
        String categoriesJson = mockMvc.perform(get("/api/v1/categories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        JsonNode categories = objectMapper.readTree(categoriesJson).path("data");
        long foodCategoryId = findCategoryId(categories.path("expense"), "식비");
        long salaryCategoryId = findCategoryId(categories.path("income"), "월급");

        String createCategoryJson = mockMvc.perform(post("/api/v1/categories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"EXPENSE\",\"name\":\"데이트\",\"iconKey\":\"heart\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("데이트"))
                .andReturn().getResponse().getContentAsString();
        long customCategoryId = objectMapper.readTree(createCategoryJson).path("data").path("id").asLong();

        mockMvc.perform(patch("/api/v1/categories/" + customCategoryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"데이트(수정)\",\"iconKey\":\"heart2\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("데이트(수정)"));

        LocalDate date = LocalDate.of(2026, 12, 19);

        String createTxJson = mockMvc.perform(post("/api/v1/transactions")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"EXPENSE\",\"categoryId\":" + foodCategoryId
                                + ",\"content\":\"편의점\",\"amount\":4000,\"date\":\"" + date + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        long transactionId = objectMapper.readTree(createTxJson).path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/transactions/bulk")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"transactions\":["
                                + "{\"type\":\"EXPENSE\",\"categoryId\":" + foodCategoryId
                                + ",\"content\":\"아메리카노\",\"amount\":4500,\"date\":\"" + date + "\"},"
                                + "{\"type\":\"INCOME\",\"categoryId\":" + salaryCategoryId
                                + ",\"content\":\"용돈\",\"amount\":100000,\"date\":\"" + date + "\"}"
                                + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2));

        // daily_summary / monthly_summary 가 트랜잭션 생성에 맞춰 정확히 갱신되는지 검증 (summary_month 컬럼 회귀 테스트)
        mockMvc.perform(get("/api/v1/transactions")
                        .param("year", String.valueOf(date.getYear()))
                        .param("month", String.valueOf(date.getMonthValue()))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalExpense").value(8500))
                .andExpect(jsonPath("$.data.totalIncome").value(100000))
                .andExpect(jsonPath("$.data.transactions.length()").value(3));

        mockMvc.perform(patch("/api/v1/transactions/" + transactionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"EXPENSE\",\"categoryId\":" + foodCategoryId
                                + ",\"content\":\"편의점(수정)\",\"amount\":5000,\"date\":\"" + date + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.amount").value(5000));

        mockMvc.perform(delete("/api/v1/transactions/" + transactionId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/api/v1/categories/" + customCategoryId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk());
    }

    @Test
    void 인증_헤더가_없으면_보호된_API는_401이다() throws Exception {
        mockMvc.perform(get("/api/v1/categories"))
                .andExpect(status().isUnauthorized());
    }

    private long findCategoryId(JsonNode categoryArray, String name) {
        for (JsonNode node : categoryArray) {
            if (name.equals(node.path("name").asText())) {
                return node.path("id").asLong();
            }
        }
        throw new IllegalStateException("카테고리를 찾을 수 없습니다: " + name);
    }
}
