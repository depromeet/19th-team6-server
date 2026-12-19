package com.example.demo.service.group.event.kafka;

import com.example.demo.service.group.event.ChatEvent;
import com.example.demo.service.group.realtime.ChatRealtimeDispatcher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * CHAT_BROKER=kafka: 모든 인스턴스가 토픽을 받아서 자기에게 붙은 웹소켓으로 보낸다.
 * 컨슈머 그룹 id 는 인스턴스마다 다르고(chat-ws-{uuid}) 최신 오프셋부터 읽는다 (놓친 건 앱이 afterId 조회로 채움).
 * 처리 실패는 재시도하지 않고 로그만 남긴다.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "chat.broker", havingValue = "kafka")
@RequiredArgsConstructor
public class ChatKafkaListener {

    public static final String LISTENER_ID = "chatEventListener";

    private final ChatRealtimeDispatcher dispatcher;
    private final ObjectMapper objectMapper;

    @KafkaListener(id = LISTENER_ID, topics = "${chat.kafka.topic}", groupId = "chat-ws-${random.uuid}",
            properties = "auto.offset.reset=latest")
    public void onMessage(String value) {
        try {
            dispatcher.dispatch(objectMapper.readValue(value, ChatEvent.class));
        } catch (RuntimeException e) {
            log.warn("카프카 채팅 이벤트 처리 실패 {}", value, e);
        }
    }
}
