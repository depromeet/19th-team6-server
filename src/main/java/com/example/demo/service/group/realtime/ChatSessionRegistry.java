package com.example.demo.service.group.realtime;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

/** 이 서버에 붙은 웹소켓 연결 (회원 id → 연결 여러 개). 인스턴스마다 따로 가진다. */
@Component
public class ChatSessionRegistry {

    private final Map<String, ChatSession> sessions = new ConcurrentHashMap<>();
    private final Map<Long, Set<ChatSession>> sessionsByMember = new ConcurrentHashMap<>();
    private final int sendTimeLimitMillis;
    private final int bufferSizeLimit;

    public ChatSessionRegistry(@Value("${chat.websocket.send-time-limit-ms:5000}") int sendTimeLimitMillis,
                               @Value("${chat.websocket.buffer-size-limit:262144}") int bufferSizeLimit) {
        this.sendTimeLimitMillis = sendTimeLimitMillis;
        this.bufferSizeLimit = bufferSizeLimit;
    }

    public ChatSession register(WebSocketSession raw, Long memberId, Instant expiresAt) {
        String id = raw.getId();
        ChatSession session = new ChatSession(raw, memberId, expiresAt, sendTimeLimitMillis, bufferSizeLimit,
                () -> unregister(id));
        sessions.put(id, session);
        sessionsByMember.computeIfAbsent(memberId, key -> ConcurrentHashMap.newKeySet()).add(session);
        return session;
    }

    public void unregister(String sessionId) {
        ChatSession session = sessions.remove(sessionId);
        if (session == null) {
            return;
        }
        sessionsByMember.computeIfPresent(session.getMemberId(), (memberId, set) -> {
            set.remove(session);
            return set.isEmpty() ? null : set;
        });
    }

    public Optional<ChatSession> find(String sessionId) {
        return Optional.ofNullable(sessions.get(sessionId));
    }

    public List<ChatSession> sessionsOf(Long memberId) {
        Set<ChatSession> set = sessionsByMember.get(memberId);
        return set == null ? List.of() : List.copyOf(set);
    }

    public boolean hasSessions(Long memberId) {
        return sessionsByMember.containsKey(memberId);
    }

    public boolean isEmpty() {
        return sessions.isEmpty();
    }

    public Collection<ChatSession> all() {
        return List.copyOf(sessions.values());
    }
}
