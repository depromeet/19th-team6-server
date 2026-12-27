package com.example.demo.controller.image;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.dto.image.ImageFileRequest;
import com.example.demo.dto.image.ImagePurpose;
import com.example.demo.dto.image.PresignedUrlRequest;
import com.example.demo.dto.image.PresignedUrlResponse;
import com.example.demo.exception.image.ImageErrorCode;
import com.example.demo.global.config.OpenApiConfig;
import com.example.demo.global.config.SecurityConfig;
import com.example.demo.global.config.WebMvcConfig;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.security.jwt.JwtAuthenticationEntryPoint;
import com.example.demo.global.security.jwt.JwtProperties;
import com.example.demo.global.security.jwt.JwtProvider;
import com.example.demo.service.image.ImageUploadService;
import java.time.LocalDateTime;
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

@WebMvcTest(controllers = ImageController.class)
@Import({SecurityConfig.class, OpenApiConfig.class, WebMvcConfig.class, JwtProvider.class,
        JwtAuthenticationEntryPoint.class})
@EnableConfigurationProperties(JwtProperties.class)
class ImageControllerTest {

    private static final long MEMBER_ID = 7L;
    private static final String URL = "/api/v1/images/presigned-urls";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtProvider jwtProvider;

    @MockitoBean
    private ImageUploadService imageUploadService;

    @Test
    void 토큰이_없으면_401() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(body("image/png", 10)))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(imageUploadService);
    }

    @Test
    void 발급_결과를_요청_순서대로_돌려준다() throws Exception {
        PresignedUrlRequest request = new PresignedUrlRequest(ImagePurpose.SHOULD_I_BUY, List.of(
                new ImageFileRequest("image/jpeg", 1L), new ImageFileRequest("image/png", 10L * 1024 * 1024)));
        given(imageUploadService.createPresignedUrls(MEMBER_ID, request)).willReturn(List.of(
                new PresignedUrlResponse("https://s3/put-1", "https://cdn/1.jpg", LocalDateTime.of(2026, 12, 25, 12, 5)),
                new PresignedUrlResponse("https://s3/put-2", "https://cdn/2.png", LocalDateTime.of(2026, 12, 25, 12, 5))));

        mockMvc.perform(auth(post(URL)).content("""
                        {"purpose":"SHOULD_I_BUY","files":[{"contentType":"image/jpeg","size":1},
                         {"contentType":"image/png","size":10485760}]}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(2))
                .andExpect(jsonPath("$.data[0].uploadUrl").value("https://s3/put-1"))
                .andExpect(jsonPath("$.data[0].imageUrl").value("https://cdn/1.jpg"))
                .andExpect(jsonPath("$.data[0].expiresAt").value("2026-12-25T12:05:00+09:00"))
                .andExpect(jsonPath("$.data[1].imageUrl").value("https://cdn/2.png"));
    }

    @Test
    void 형식_크기_개수_purpose_위반은_400() throws Exception {
        String file = "{\"contentType\":\"image/png\",\"size\":10}";
        for (String body : List.of(
                body("image/gif", 10),
                body("IMAGE/PNG", 10),
                body("application/pdf", 10),
                body("image/png", 0),
                body("image/png", 10L * 1024 * 1024 + 1),
                "{\"purpose\":\"COMMENT\",\"files\":[{\"contentType\":\"image/png\"}]}",
                "{\"purpose\":\"COMMENT\",\"files\":[]}",
                "{\"purpose\":\"COMMENT\"}",
                "{\"purpose\":\"COMMENT\",\"files\":[%s,%s,%s,%s]}".formatted(file, file, file, file),
                "{\"purpose\":\"COMMENT\",\"files\":[null]}",
                "{\"files\":[%s]}".formatted(file),
                "{\"purpose\":\"PROFILE\",\"files\":[%s]}".formatted(file))) {
            mockMvc.perform(auth(post(URL)).content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("C001"));
        }
        verifyNoInteractions(imageUploadService);
    }

    @Test
    void 버킷이_설정되지_않았으면_503() throws Exception {
        given(imageUploadService.createPresignedUrls(eq(MEMBER_ID), any()))
                .willThrow(new BusinessException(ImageErrorCode.IMAGE_UPLOAD_UNAVAILABLE));

        mockMvc.perform(auth(post(URL)).content(body("image/webp", 10)))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("I001"));
    }

    private static String body(String contentType, long size) {
        return "{\"purpose\":\"COMMENT\",\"files\":[{\"contentType\":\"%s\",\"size\":%d}]}".formatted(contentType, size);
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(MEMBER_ID))
                .contentType(MediaType.APPLICATION_JSON);
    }
}
