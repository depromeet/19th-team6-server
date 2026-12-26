package com.example.demo.global.validation;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.client.s3.ImageProperties;
import com.example.demo.controller.group.ChatController;
import com.example.demo.controller.shouldibuy.ShouldIBuyCommentController;
import com.example.demo.controller.shouldibuy.ShouldIBuyController;
import com.example.demo.global.config.OpenApiConfig;
import com.example.demo.global.config.SecurityConfig;
import com.example.demo.global.config.WebMvcConfig;
import com.example.demo.global.security.jwt.JwtAuthenticationEntryPoint;
import com.example.demo.global.security.jwt.JwtProperties;
import com.example.demo.global.security.jwt.JwtProvider;
import com.example.demo.service.group.ChatMessageService;
import com.example.demo.service.shouldibuy.ShouldIBuyCommentService;
import com.example.demo.service.shouldibuy.ShouldIBuyService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** image.public-base-url 이 설정되면 살까말까 상품 · 댓글 imageUrls, 채팅 imageUrl 은 그 주소로 시작해야 한다. */
@WebMvcTest(controllers = {ShouldIBuyController.class, ShouldIBuyCommentController.class, ChatController.class})
@Import({SecurityConfig.class, OpenApiConfig.class, WebMvcConfig.class, JwtProvider.class,
        JwtAuthenticationEntryPoint.class})
@EnableConfigurationProperties({JwtProperties.class, ImageProperties.class})
@TestPropertySource(properties = "image.public-base-url=https://cdn.test.example/")
class UploadedImageUrlValidationTest {

    private static final String OURS = "https://cdn.test.example/comment/7/2026/12/25/a.jpg";
    private static final String[] OTHERS = {
            "https://img.other.example/a.jpg",
            "https://cdn.test.example.evil.example/a.jpg",
            "http://cdn.test.example/a.jpg",
            "https://cdn.test.example"};

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtProvider jwtProvider;

    @MockitoBean
    private ShouldIBuyService shouldIBuyService;
    @MockitoBean
    private ShouldIBuyCommentService commentService;
    @MockitoBean
    private ChatMessageService chatMessageService;

    @Test
    void 살까말까_상품_imageUrls() throws Exception {
        for (String other : OTHERS) {
            expectBadRequest(post("/api/v1/should-i-buys"), createBody("\"" + OURS + "\",\"" + other + "\""));
            expectBadRequest(patch("/api/v1/should-i-buys/1"), updateBody(other));
        }
        verifyNoInteractions(shouldIBuyService);

        mockMvc.perform(auth(post("/api/v1/should-i-buys")).content(createBody("\"" + OURS + "\"")))
                .andExpect(status().isOk());
        mockMvc.perform(auth(patch("/api/v1/should-i-buys/1")).content(updateBody(OURS)))
                .andExpect(status().isOk());
    }

    @Test
    void 댓글_imageUrls() throws Exception {
        for (String other : OTHERS) {
            expectBadRequest(post("/api/v1/should-i-buys/1/comments"), commentBody(other));
        }
        verifyNoInteractions(commentService);

        mockMvc.perform(auth(post("/api/v1/should-i-buys/1/comments")).content(commentBody(OURS)))
                .andExpect(status().isOk());
    }

    @Test
    void 채팅_imageUrl() throws Exception {
        for (String other : OTHERS) {
            expectBadRequest(post("/api/v1/groups/1/messages"), chatBody(other));
        }
        verifyNoInteractions(chatMessageService);

        mockMvc.perform(auth(post("/api/v1/groups/1/messages")).content(chatBody(OURS)))
                .andExpect(status().isOk());
    }

    private void expectBadRequest(MockHttpServletRequestBuilder builder, String body) throws Exception {
        mockMvc.perform(auth(builder).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("C001"));
    }

    private static String createBody(String imageUrls) {
        return """
                {"type":"BUY_OR_NOT","title":"에어팟 살까","products":[{"price":1000,"imageUrls":[%s]}],
                 "groupIds":[1],"duration":"H24"}
                """.formatted(imageUrls);
    }

    private static String updateBody(String imageUrl) {
        return """
                {"title":"제목","products":[{"productId":10,"price":1000,"imageUrls":["%s"]}],"groupIds":[1]}
                """.formatted(imageUrl);
    }

    private static String commentBody(String imageUrl) {
        return "{\"imageUrls\":[\"%s\"],\"visibility\":\"ALL\"}".formatted(imageUrl);
    }

    private static String chatBody(String imageUrl) {
        return "{\"type\":\"IMAGE\",\"imageUrl\":\"%s\"}".formatted(imageUrl);
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(7L))
                .contentType(MediaType.APPLICATION_JSON);
    }
}
