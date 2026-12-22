package com.example.demo.global.jackson;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.dto.group.ChatMessageResponse;
import com.example.demo.dto.group.ChatSocketMessage;
import com.example.demo.entity.group.MessageType;
import com.example.demo.global.response.ApiResponse;
import com.example.demo.service.group.event.ChatEventType;
import java.time.LocalDateTime;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import tools.jackson.databind.ObjectMapper;

/**
 * 스프링이 만든 ObjectMapper(MVC 응답 · 웹소켓 전송에 쓰임)의 LocalDateTime 형식.
 * ({@link com.example.demo.ApiIntegrationTest} 와 같은 설정이라 컨텍스트를 같이 쓴다)
 */
@SpringBootTest
@AutoConfigureMockMvc
class LocalDateTimeJsonFormatTest {

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void 웹소켓_메시지의_시각은_소수점_없이_초까지_나간다() {
        ChatMessageResponse message = new ChatMessageResponse(1L, MessageType.TEXT, null, false, "안녕", null, null,
                null, null, null, LocalDateTime.of(2026, 12, 20, 10, 15, 30, 123_456_789));

        String json = objectMapper.writeValueAsString(new ChatSocketMessage(ChatEventType.MESSAGE, 1L, message));

        assertThat(json).contains("\"createdAt\":\"2026-12-20T10:15:30\"");
    }

    @Test
    void 초가_0이어도_초까지_나간다() {
        String json = objectMapper.writeValueAsString(
                ApiResponse.success(Map.of("at", LocalDateTime.of(2026, 12, 20, 10, 15))));

        assertThat(json).isEqualTo("{\"data\":{\"at\":\"2026-12-20T10:15:00\"}}");
    }

    @Test
    void 요청_파싱은_그대로_소수점과_초_생략을_허용한다() {
        assertThat(objectMapper.readValue("\"2026-12-20T10:15:30.123\"", LocalDateTime.class))
                .isEqualTo(LocalDateTime.of(2026, 12, 20, 10, 15, 30, 123_000_000));
        assertThat(objectMapper.readValue("\"2026-12-20T10:15\"", LocalDateTime.class))
                .isEqualTo(LocalDateTime.of(2026, 12, 20, 10, 15));
    }
}
