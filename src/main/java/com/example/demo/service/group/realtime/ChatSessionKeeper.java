package com.example.demo.service.group.realtime;

import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;

/**
 * 연결 관리: 토큰 만료 시각에 끊고, ping-interval(기본 30초)마다 ping 을 보낸다.
 * ping 을 두 번 보내는 동안 pong 이 없거나 이미 끊긴 세션은 정리한다.
 */
@Slf4j
@Component
public class ChatSessionKeeper implements DisposableBean {

    private final ChatSessionRegistry registry;
    private final Duration pingInterval;
    private final ScheduledExecutorService scheduler;

    public ChatSessionKeeper(ChatSessionRegistry registry,
                             @Value("${chat.websocket.ping-interval:30s}") Duration pingInterval) {
        this.registry = registry;
        this.pingInterval = pingInterval;
        this.scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "chat-ws-keeper");
            thread.setDaemon(true);
            return thread;
        });
        long millis = pingInterval.toMillis();
        scheduler.scheduleAtFixedRate(this::sweep, millis, millis, TimeUnit.MILLISECONDS);
    }

    /** 연결 직후 호출: 토큰 만료 시각에 연결을 끊도록 예약한다. */
    public void watch(ChatSession session) {
        long delay = Math.max(0, Duration.between(Instant.now(), session.getExpiresAt()).toMillis());
        session.setExpiryTask(scheduler.schedule(() -> session.close(ChatSession.TOKEN_EXPIRED),
                delay, TimeUnit.MILLISECONDS));
    }

    void sweep() {
        Instant now = Instant.now();
        Instant pongDeadline = now.minus(pingInterval.multipliedBy(2));
        for (ChatSession session : registry.all()) {
            try {
                if (!session.isOpen()) {
                    registry.unregister(session.getId());
                } else if (session.isExpired(now)) {
                    session.close(ChatSession.TOKEN_EXPIRED);
                } else if (session.getLastPongAt().isBefore(pongDeadline)) {
                    session.close(CloseStatus.SESSION_NOT_RELIABLE);
                } else {
                    session.ping();
                }
            } catch (RuntimeException e) {
                log.warn("웹소켓 세션 점검 실패 session={}", session.getId(), e);
            }
        }
    }

    @Override
    public void destroy() {
        scheduler.shutdownNow();
    }
}
