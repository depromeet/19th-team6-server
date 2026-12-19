package com.example.demo.global.websocket;

import com.example.demo.service.group.realtime.ChatSession;
import com.example.demo.service.group.realtime.ChatSessionKeeper;
import com.example.demo.service.group.realtime.ChatSessionRegistry;
import jakarta.websocket.Session;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.PongMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.adapter.NativeWebSocketSession;
import org.springframework.web.socket.handler.AbstractWebSocketHandler;

/**
 * /ws: 서버 → 앱 전용 실시간 채널 (STOMP 없음). 앱이 보내는 메시지는 무시한다.
 * 한 회원이 여러 기기로 동시에 연결할 수 있다.
 */
@Component
@RequiredArgsConstructor
public class ChatWebSocketHandler extends AbstractWebSocketHandler {

    /** Tomcat 이 한 번의 블로킹 전송을 기다리는 최대 시간 (느린 소켓이 전송 스레드를 오래 붙잡지 않게) */
    private static final String TOMCAT_BLOCKING_SEND_TIMEOUT = "org.apache.tomcat.websocket.BLOCKING_SEND_TIMEOUT";
    private static final long BLOCKING_SEND_TIMEOUT_MILLIS = 5_000L;

    private final ChatSessionRegistry registry;
    private final ChatSessionKeeper keeper;

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        if (session instanceof NativeWebSocketSession nativeSession) {
            Session tomcatSession = nativeSession.getNativeSession(Session.class);
            if (tomcatSession != null) {
                tomcatSession.getUserProperties().put(TOMCAT_BLOCKING_SEND_TIMEOUT, BLOCKING_SEND_TIMEOUT_MILLIS);
            }
        }
        Long memberId = (Long) session.getAttributes().get(JwtHandshakeInterceptor.MEMBER_ID);
        Instant expiresAt = (Instant) session.getAttributes().get(JwtHandshakeInterceptor.EXPIRES_AT);
        ChatSession chatSession = registry.register(session, memberId, expiresAt);
        keeper.watch(chatSession);
    }

    @Override
    protected void handlePongMessage(WebSocketSession session, PongMessage message) {
        registry.find(session.getId()).ifPresent(ChatSession::markAlive);
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        registry.find(session.getId()).ifPresent(chatSession -> chatSession.close(CloseStatus.SERVER_ERROR));
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        registry.unregister(session.getId());
    }
}
