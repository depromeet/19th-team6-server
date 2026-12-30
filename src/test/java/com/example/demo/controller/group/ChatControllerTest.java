package com.example.demo.controller.group;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.demo.dto.group.ChatMessageListResponse;
import com.example.demo.dto.group.ChatMessageResponse;
import com.example.demo.dto.group.ChatMessageSendRequest;
import com.example.demo.dto.group.ChatSendType;
import com.example.demo.dto.group.ReadResponse;
import com.example.demo.entity.group.MessageType;
import com.example.demo.exception.group.GroupErrorCode;
import com.example.demo.global.config.OpenApiConfig;
import com.example.demo.global.config.SecurityConfig;
import com.example.demo.global.config.WebMvcConfig;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.security.jwt.JwtAuthenticationEntryPoint;
import com.example.demo.global.security.jwt.JwtProperties;
import com.example.demo.global.security.jwt.JwtProvider;
import com.example.demo.service.group.ChatMessageService;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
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

@WebMvcTest(controllers = {ChatController.class, TransactionShareController.class})
@Import({SecurityConfig.class, OpenApiConfig.class, WebMvcConfig.class, JwtProvider.class,
        JwtAuthenticationEntryPoint.class})
@EnableConfigurationProperties(JwtProperties.class)
class ChatControllerTest {

    private static final long MEMBER_ID = 7L;

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtProvider jwtProvider;

    @MockitoBean
    private ChatMessageService chatMessageService;

    @Test
    void 토큰이_없으면_401() throws Exception {
        mockMvc.perform(get("/api/v1/groups/1/messages"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/transactions/share").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(chatMessageService);
    }

    @Test
    void 메시지_전송_검증() throws Exception {
        for (String body : List.of(
                "{\"content\":\"안녕\"}",
                "{\"type\":\"TEXT\",\"content\":\"" + "가".repeat(1001) + "\"}",
                "{\"type\":\"IMAGE\",\"imageUrl\":\"ftp://img\"}",
                "{\"type\":\"TRANSACTION\",\"content\":\"x\"}")) {
            mockMvc.perform(auth(post("/api/v1/groups/1/messages")).content(body))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(chatMessageService);

        mockMvc.perform(auth(post("/api/v1/groups/1/messages")).content("{\"type\":\"TEXT\",\"content\":\"안녕\"}"))
                .andExpect(status().isOk());
        verify(chatMessageService).send(1L, MEMBER_ID, new ChatMessageSendRequest(ChatSendType.TEXT, "안녕", null));
    }

    @Test
    void 조회_파라미터_기본값과_전달() throws Exception {
        given(chatMessageService.getMessages(eq(1L), eq(MEMBER_ID), any(), any(), eq(50)))
                .willReturn(new ChatMessageListResponse(List.of(), false));

        mockMvc.perform(auth(get("/api/v1/groups/1/messages")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hasMore").value(false));
        verify(chatMessageService).getMessages(1L, MEMBER_ID, null, null, 50);

        mockMvc.perform(auth(get("/api/v1/groups/1/messages").param("beforeId", "30").param("size", "20")))
                .andExpect(status().isOk());
        verify(chatMessageService).getMessages(1L, MEMBER_ID, 30L, null, 20);
    }

    @Test
    void 응답_시각은_소수점_없이_초까지_나간다() throws Exception {
        ChatMessageResponse message = new ChatMessageResponse(120L, MessageType.TEXT, null, false, false, "안녕", null, null,
                null, null, null, LocalDateTime.of(2026, 12, 20, 10, 15, 0, 987_654_321));
        given(chatMessageService.getMessages(eq(1L), eq(MEMBER_ID), any(), any(), eq(50)))
                .willReturn(new ChatMessageListResponse(List.of(message), false));

        mockMvc.perform(auth(get("/api/v1/groups/1/messages")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.messages[0].createdAt").value("2026-12-20T10:15:00+09:00"));
    }

    @Test
    void 커서를_둘_다_주면_400() throws Exception {
        given(chatMessageService.getMessages(1L, MEMBER_ID, 30L, 10L, 50))
                .willThrow(new BusinessException(GroupErrorCode.INVALID_CURSOR));

        mockMvc.perform(auth(get("/api/v1/groups/1/messages").param("beforeId", "30").param("afterId", "10")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("G006"));
    }

    @Test
    void 읽음_처리() throws Exception {
        given(chatMessageService.read(1L, MEMBER_ID, 120L)).willReturn(new ReadResponse(120L, 0));

        mockMvc.perform(auth(put("/api/v1/groups/1/read")).content("{\"messageId\":120}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.lastReadMessageId").value(120))
                .andExpect(jsonPath("$.data.unreadCount").value(0));
        mockMvc.perform(auth(put("/api/v1/groups/1/read")).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void 소비_공유와_월말결산_요청() throws Exception {
        mockMvc.perform(auth(post("/api/v1/groups/1/messages/transactions")).content("{\"transactionIds\":[1,2]}"))
                .andExpect(status().isOk());
        verify(chatMessageService).shareTransactions(1L, MEMBER_ID, List.of(1L, 2L));

        String tooMany = IntStream.rangeClosed(1, 21).mapToObj(String::valueOf).collect(Collectors.joining(","));
        mockMvc.perform(auth(post("/api/v1/groups/1/messages/transactions")).content("{\"transactionIds\":[" + tooMany + "]}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(auth(post("/api/v1/groups/1/messages/transactions")).content("{\"transactionIds\":[]}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(auth(post("/api/v1/groups/1/messages/monthly-recap")).content("{\"yearMonth\":\"2026-12\"}"))
                .andExpect(status().isOk());
        verify(chatMessageService).shareMonthlyRecap(1L, MEMBER_ID, YearMonth.of(2026, 12));
        mockMvc.perform(auth(post("/api/v1/groups/1/messages/monthly-recap")).content("{\"yearMonth\":\"2026-13\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void 여러_그룹_공유_요청_검증() throws Exception {
        mockMvc.perform(auth(post("/api/v1/transactions/share"))
                        .content("{\"items\":[{\"transactionId\":1,\"groupIds\":[1,2]}]}"))
                .andExpect(status().isOk());
        verify(chatMessageService).shareTransactionsToGroups(eq(MEMBER_ID), any());

        for (String body : List.of(
                "{\"items\":[]}",
                "{\"items\":[{\"transactionId\":1,\"groupIds\":[]}]}",
                "{\"items\":[{\"groupIds\":[1]}]}")) {
            mockMvc.perform(auth(post("/api/v1/transactions/share")).content(body))
                    .andExpect(status().isBadRequest());
        }
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder builder) {
        return builder.header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(MEMBER_ID))
                .contentType(MediaType.APPLICATION_JSON);
    }
}
