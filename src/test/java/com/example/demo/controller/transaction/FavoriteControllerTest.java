package com.example.demo.controller.transaction;

import static org.mockito.ArgumentMatchers.any;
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

import com.example.demo.dto.transaction.FavoriteCreateRequest;
import com.example.demo.dto.transaction.FavoriteListResponse;
import com.example.demo.dto.transaction.FavoriteResponse;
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

@WebMvcTest(controllers = FavoriteController.class)
@Import({SecurityConfig.class, OpenApiConfig.class, WebMvcConfig.class, JwtProvider.class,
        JwtAuthenticationEntryPoint.class})
@EnableConfigurationProperties(JwtProperties.class)
class FavoriteControllerTest {

    private static final long MEMBER_ID = 7L;

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtProvider jwtProvider;

    @MockitoBean
    private FavoriteService favoriteService;

    @Test
    void 토큰이_없으면_401() throws Exception {
        mockMvc.perform(get("/api/v1/favorites"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(favoriteService);
    }

    @Test
    void 목록() throws Exception {
        given(favoriteService.getFavorites(MEMBER_ID)).willReturn(new FavoriteListResponse(1, 14, List.of(
                new FavoriteResponse(50L, TransactionType.EXPENSE, 1L, "식비", "food", true, "학식", 5500))));

        mockMvc.perform(auth(get("/api/v1/favorites")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.count").value(1))
                .andExpect(jsonPath("$.data.maxCount").value(14))
                .andExpect(jsonPath("$.data.favorites[0].content").value("학식"));
    }

    @Test
    void 기존_내역에서_추가() throws Exception {
        given(favoriteService.add(eq(MEMBER_ID), any())).willReturn(
                new FavoriteResponse(50L, TransactionType.EXPENSE, 1L, "식비", "food", true, "학식", 5500));

        mockMvc.perform(auth(post("/api/v1/favorites")).content("{\"transactionId\":100}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(50));
        verify(favoriteService).add(MEMBER_ID, new FavoriteCreateRequest(100L, null, null, null));
    }

    @Test
    void 금액이_범위를_벗어나면_400() throws Exception {
        mockMvc.perform(auth(post("/api/v1/favorites")).content("{\"categoryId\":1,\"content\":\"학식\",\"amount\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("C001"));
        verifyNoInteractions(favoriteService);
    }

    @Test
    void 개수_초과는_400_T009() throws Exception {
        given(favoriteService.add(eq(MEMBER_ID), any()))
                .willThrow(new BusinessException(TransactionErrorCode.FAVORITE_LIMIT_EXCEEDED));

        mockMvc.perform(auth(post("/api/v1/favorites")).content("{\"categoryId\":1,\"content\":\"학식\",\"amount\":5500}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("T009"));
    }

    @Test
    void 다른_회원의_즐겨찾기_삭제는_403_T008() throws Exception {
        org.mockito.BDDMockito.willThrow(new BusinessException(TransactionErrorCode.FAVORITE_ACCESS_DENIED))
                .given(favoriteService).delete(MEMBER_ID, 50L);

        mockMvc.perform(auth(delete("/api/v1/favorites/50")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("T008"));
    }

    @Test
    void 수정하면_등록과_같은_형식으로_응답한다() throws Exception {
        given(favoriteService.update(eq(MEMBER_ID), eq(50L), any())).willReturn(
                new FavoriteResponse(50L, TransactionType.EXPENSE, 2L, "카페", "cafe", true, "아아", 4500));

        mockMvc.perform(auth(patch("/api/v1/favorites/50")).content("{\"categoryId\":2,\"content\":\"아아\",\"amount\":4500}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(50))
                .andExpect(jsonPath("$.data.categoryName").value("카페"))
                .andExpect(jsonPath("$.data.amount").value(4500));
        verify(favoriteService).update(MEMBER_ID, 50L, new FavoriteCreateRequest(null, 2L, "아아", 4500));
    }

    @Test
    void 수정도_금액이_범위를_벗어나면_400() throws Exception {
        mockMvc.perform(auth(patch("/api/v1/favorites/50")).content("{\"categoryId\":1,\"content\":\"학식\",\"amount\":100000000}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("C001"));
        verifyNoInteractions(favoriteService);
    }

    @Test
    void 다른_회원의_즐겨찾기_수정은_403_T008() throws Exception {
        given(favoriteService.update(eq(MEMBER_ID), eq(50L), any()))
                .willThrow(new BusinessException(TransactionErrorCode.FAVORITE_ACCESS_DENIED));

        mockMvc.perform(auth(patch("/api/v1/favorites/50")).content("{\"categoryId\":1,\"content\":\"학식\",\"amount\":5500}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("T008"));
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(MEMBER_ID))
                .contentType(MediaType.APPLICATION_JSON);
    }
}
