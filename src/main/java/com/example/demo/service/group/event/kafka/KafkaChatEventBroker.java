package com.example.demo.service.group.event.kafka;

import com.example.demo.service.group.event.ChatEvent;
import com.example.demo.service.group.event.ChatEventBroker;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * CHAT_BROKER=kafka: 토픽(chat-message)에 key=groupId 로 올린다 (같은 그룹은 같은 파티션 → 순서 유지).
 * 값은 id 만 담은 {@link ChatEvent} JSON. 전송 실패는 로그만 남긴다.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "chat.broker", havingValue = "kafka")
public class KafkaChatEventBroker implements ChatEventBroker {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;
    private final String topic;

    public KafkaChatEventBroker(KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper,
                                @Value("${chat.kafka.topic}") String topic) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
        this.topic = topic;
    }

    @Override
    public void send(ChatEvent event) {
        kafkaTemplate.send(topic, String.valueOf(event.groupId()), objectMapper.writeValueAsString(event))
                .whenComplete((result, e) -> {
                    if (e != null) {
                        log.warn("카프카 채팅 이벤트 전송 실패 {}: {}", event, e.getMessage());
                    }
                });
    }
}
