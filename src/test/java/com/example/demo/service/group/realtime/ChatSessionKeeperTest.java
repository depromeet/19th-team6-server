package com.example.demo.service.group.realtime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PingMessage;
import org.springframework.web.socket.WebSocketSession;

class ChatSessionKeeperTest {

    private final ChatSessionRegistry registry = new ChatSessionRegistry(5000, 64 * 1024);
    private final ChatSessionKeeper keeper = new ChatSessionKeeper(registry, Duration.ofMillis(100));

    @AfterEach
    void tearDown() {
        keeper.destroy();
    }

    @Test
    void 주기마다_ping_을_보내고_pong_이_없으면_끊고_정리한다() throws Exception {
        WebSocketSession raw = openSession("silent");
        registry.register(raw, 1L, Instant.now().plusSeconds(3600));

        await().atMost(Duration.ofSeconds(5)).until(() -> registry.sessionsOf(1L).isEmpty());

        verify(raw, atLeastOnce()).sendMessage(isA(PingMessage.class));
        verify(raw).close(CloseStatus.SESSION_NOT_RELIABLE);
    }

    @Test
    void pong_이_오면_연결을_유지한다() throws Exception {
        WebSocketSession raw = openSession("alive");
        ChatSession session = registry.register(raw, 2L, Instant.now().plusSeconds(3600));

        for (int i = 0; i < 10; i++) {
            session.markAlive();
            Thread.sleep(50);
        }

        assertThat(registry.sessionsOf(2L)).containsExactly(session);
    }

    @Test
    void 토큰_만료_시각에_4401_로_끊는다() throws Exception {
        WebSocketSession raw = openSession("expiring");
        keeper.watch(registry.register(raw, 3L, Instant.now().plusMillis(200)));

        await().atMost(Duration.ofSeconds(5)).until(() -> registry.sessionsOf(3L).isEmpty());

        verify(raw).close(ChatSession.TOKEN_EXPIRED);
    }

    private static WebSocketSession openSession(String id) throws Exception {
        WebSocketSession raw = mock(WebSocketSession.class);
        given(raw.getId()).willReturn(id);
        given(raw.isOpen()).willReturn(true);
        return raw;
    }
}
