package com.example.demo.global.jackson;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.dto.group.ChatMessageResponse;
import com.example.demo.dto.group.ChatSocketMessage;
import com.example.demo.entity.group.MessageType;
import com.example.demo.global.response.ApiResponse;
import com.example.demo.service.group.event.ChatEventType;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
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
    void 웹소켓_메시지의_시각은_소수점_없이_오프셋을_붙여_나간다() {
        ChatMessageResponse message = new ChatMessageResponse(1L, MessageType.TEXT, null, false, false, "안녕", null, null,
                null, null, null, LocalDateTime.of(2026, 12, 20, 10, 15, 30, 123_456_789));

        String json = objectMapper.writeValueAsString(new ChatSocketMessage(ChatEventType.MESSAGE, 1L, message));

        assertThat(json).contains("\"createdAt\":\"2026-12-20T10:15:30+09:00\"");
    }

    @Test
    void 응답의_시각은_초까지_오프셋을_붙여_나간다() {
        String json = objectMapper.writeValueAsString(
                ApiResponse.success(Map.of("at", LocalDateTime.of(2027, 1, 20, 4, 48, 5))));

        assertThat(json).isEqualTo("{\"data\":{\"at\":\"2027-01-20T04:48:05+09:00\"}}");
    }

    @Test
    void 초가_0이어도_초까지_나간다() {
        assertThat(objectMapper.writeValueAsString(LocalDateTime.of(2026, 12, 20, 10, 15)))
                .isEqualTo("\"2026-12-20T10:15:00+09:00\"");
    }

    @Test
    void 날짜와_연월은_그대로다() {
        assertThat(objectMapper.writeValueAsString(LocalDate.of(2026, 12, 25))).isEqualTo("\"2026-12-25\"");
        assertThat(objectMapper.writeValueAsString(YearMonth.of(2026, 12))).isEqualTo("\"2026-12\"");
    }

    @Test
    void 요청의_서울_오프셋은_그대로_받는다() {
        assertThat(objectMapper.readValue("\"2027-01-20T04:48:05+09:00\"", LocalDateTime.class))
                .isEqualTo(LocalDateTime.of(2027, 1, 20, 4, 48, 5));
    }

    @Test
    void 요청의_UTC_시각은_서울_시각으로_바꿔_받는다() {
        assertThat(objectMapper.readValue("\"2027-01-19T19:48:05Z\"", LocalDateTime.class))
                .isEqualTo(LocalDateTime.of(2027, 1, 20, 4, 48, 5));
        assertThat(objectMapper.readValue("\"2027-01-19T19:48:05.5-00:00\"", LocalDateTime.class))
                .isEqualTo(LocalDateTime.of(2027, 1, 20, 4, 48, 5, 500_000_000));
    }

    @Test
    void 요청의_오프셋_없는_기존_형식도_허용한다() {
        assertThat(objectMapper.readValue("\"2026-12-20T10:15:30\"", LocalDateTime.class))
                .isEqualTo(LocalDateTime.of(2026, 12, 20, 10, 15, 30));
        assertThat(objectMapper.readValue("\"2026-12-20T10:15:30.123\"", LocalDateTime.class))
                .isEqualTo(LocalDateTime.of(2026, 12, 20, 10, 15, 30, 123_000_000));
        assertThat(objectMapper.readValue("\"2026-12-20T10:15\"", LocalDateTime.class))
                .isEqualTo(LocalDateTime.of(2026, 12, 20, 10, 15));
    }

    @Test
    void 응답으로_나간_시각을_다시_읽으면_같은_시각이다() {
        LocalDateTime at = LocalDateTime.of(2026, 12, 20, 10, 15, 30);

        assertThat(objectMapper.readValue(objectMapper.writeValueAsString(at), LocalDateTime.class)).isEqualTo(at);
    }
}
