package com.example.demo.service.group.realtime;

import java.io.IOException;
import java.time.Instant;
import java.util.concurrent.ScheduledFuture;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PingMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;

/**
 * 연결 하나 (한 회원이 기기마다 하나씩 가질 수 있다).
 * 세션은 ConcurrentWebSocketSessionDecorator 로 감싸서 여러 스레드가 동시에 써도 한 번에 하나씩 보내고,
 * 보내는 데 sendTimeLimit 을 넘기거나 밀린 양이 bufferSizeLimit 을 넘는 느린 세션은 끊는다.
 */
@Slf4j
public final class ChatSession {

    /** 토큰 만료로 서버가 끊을 때의 close 코드 (앱은 토큰을 갱신하고 다시 연결) */
    public static final CloseStatus TOKEN_EXPIRED = new CloseStatus(4401, "token expired");

    private final WebSocketSession session;
    @Getter
    private final Long memberId;
    @Getter
    private final Instant expiresAt;
    private final Runnable onClose;
    private volatile Instant lastPongAt;
    private volatile ScheduledFuture<?> expiryTask;

    ChatSession(WebSocketSession raw, Long memberId, Instant expiresAt, int sendTimeLimitMillis, int bufferSizeLimit,
                Runnable onClose) {
        this.session = new ConcurrentWebSocketSessionDecorator(raw, sendTimeLimitMillis, bufferSizeLimit,
                ConcurrentWebSocketSessionDecorator.OverflowStrategy.TERMINATE);
        this.memberId = memberId;
        this.expiresAt = expiresAt;
        this.onClose = onClose;
        this.lastPongAt = Instant.now();
    }

    public String getId() {
        return session.getId();
    }

    public boolean isOpen() {
        return session.isOpen();
    }

    public boolean isExpired(Instant now) {
        return !now.isBefore(expiresAt);
    }

    public Instant getLastPongAt() {
        return lastPongAt;
    }

    public void markAlive() {
        this.lastPongAt = Instant.now();
    }

    void setExpiryTask(ScheduledFuture<?> expiryTask) {
        this.expiryTask = expiryTask;
    }

    public void send(TextMessage message) {
        sendOrClose(message);
    }

    void ping() {
        sendOrClose(new PingMessage());
    }

    private void sendOrClose(WebSocketMessage<?> message) {
        if (!session.isOpen()) {
            close(CloseStatus.SESSION_NOT_RELIABLE);
            return;
        }
        try {
            session.sendMessage(message);
        } catch (IOException | RuntimeException e) {
            // 끊겼거나 느려서 한도를 넘긴 세션 (SessionLimitExceededException 이면 데코레이터가 이미 닫았다)
            log.debug("웹소켓 전송 실패, 세션을 닫음 member={} session={}: {}", memberId, getId(), e.getMessage());
            close(CloseStatus.SESSION_NOT_RELIABLE);
        }
    }

    public void close(CloseStatus status) {
        ScheduledFuture<?> task = expiryTask;
        if (task != null) {
            task.cancel(false);
        }
        try {
            if (session.isOpen()) {
                session.close(status);
            }
        } catch (IOException | RuntimeException e) {
            log.debug("웹소켓 닫기 실패 session={}: {}", getId(), e.getMessage());
        } finally {
            onClose.run();
        }
    }
}
