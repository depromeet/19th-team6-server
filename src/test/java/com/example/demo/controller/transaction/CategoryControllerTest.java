package com.example.demo.controller.transaction;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.dto.transaction.CategoryListResponse;
import com.example.demo.dto.transaction.CategoryResponse;
import com.example.demo.entity.transaction.TransactionType;
import com.example.demo.exception.transaction.TransactionErrorCode;
import com.example.demo.global.config.OpenApiConfig;
import com.example.demo.global.config.SecurityConfig;
import com.example.demo.global.config.WebMvcConfig;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.security.jwt.JwtAuthenticationEntryPoint;
import com.example.demo.global.security.jwt.JwtProperties;
import com.example.demo.global.security.jwt.JwtProvider;
import com.example.demo.service.transaction.CategoryService;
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

@WebMvcTest(controllers = CategoryController.class)
@Import({SecurityConfig.class, OpenApiConfig.class, WebMvcConfig.class, JwtProvider.class,
        JwtAuthenticationEntryPoint.class})
@EnableConfigurationProperties(JwtProperties.class)
class CategoryControllerTest {

    private static final long MEMBER_ID = 7L;

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtProvider jwtProvider;

    @MockitoBean
    private CategoryService categoryService;

    @Test
    void 토큰이_없으면_401() throws Exception {
        mockMvc.perform(get("/api/v1/categories"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("A004"));
        verifyNoInteractions(categoryService);
    }

    @Test
    void 목록_조회() throws Exception {
        given(categoryService.getCategories(MEMBER_ID)).willReturn(new CategoryListResponse(
                List.of(new CategoryResponse(1L, "식비", "food", TransactionType.EXPENSE, true, false)),
                List.of()));

        mockMvc.perform(auth(get("/api/v1/categories")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.expense[0].name").value("식비"))
                .andExpect(jsonPath("$.data.expense[0].isDefault").value(true))
                .andExpect(jsonPath("$.data.expense[0].isFallback").value(false));
    }

    @Test
    void 추가_시_이름이_없거나_20자를_넘으면_400() throws Exception {
        mockMvc.perform(auth(post("/api/v1/categories")).content("{\"type\":\"EXPENSE\",\"name\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("C001"));
        mockMvc.perform(auth(post("/api/v1/categories"))
                        .content("{\"type\":\"EXPENSE\",\"name\":\"" + "가".repeat(21) + "\"}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(auth(post("/api/v1/categories")).content("{\"name\":\"데이트\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(categoryService);
    }

    @Test
    void 추가() throws Exception {
        given(categoryService.create(eq(MEMBER_ID), any())).willReturn(
                new CategoryResponse(20L, "데이트", "heart", TransactionType.EXPENSE, false, false));

        mockMvc.perform(auth(post("/api/v1/categories"))
                        .content("{\"type\":\"EXPENSE\",\"name\":\"데이트\",\"iconKey\":\"heart\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(20));
    }

    @Test
    void 기본_카테고리_삭제는_400_T005() throws Exception {
        willThrow(new BusinessException(TransactionErrorCode.DEFAULT_CATEGORY_NOT_MODIFIABLE))
                .given(categoryService).delete(MEMBER_ID, 1L);

        mockMvc.perform(auth(delete("/api/v1/categories/1")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("T005"));
    }

    @Test
    void 다른_회원의_카테고리_삭제는_403_T004() throws Exception {
        willThrow(new BusinessException(TransactionErrorCode.CATEGORY_ACCESS_DENIED))
                .given(categoryService).delete(MEMBER_ID, 30L);

        mockMvc.perform(auth(delete("/api/v1/categories/30")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("T004"));
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(MEMBER_ID))
                .contentType(MediaType.APPLICATION_JSON);
    }
}
