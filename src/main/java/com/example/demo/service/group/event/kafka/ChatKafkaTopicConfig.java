package com.example.demo.service.group.event.kafka;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * 토픽(chat-message)을 없으면 만든다.
 * 실제 생성은 {@link ChatKafkaTopicInitializer} 가 기동 후 별도 스레드에서 한다.
 */
@Configuration
@ConditionalOnProperty(name = "chat.broker", havingValue = "kafka")
public class ChatKafkaTopicConfig {

    @Bean
    public NewTopic chatMessageTopic(@Value("${chat.kafka.topic}") String topic,
                                     @Value("${chat.kafka.partitions:3}") int partitions,
                                     @Value("${chat.kafka.replicas:1}") short replicas) {
        return TopicBuilder.name(topic).partitions(partitions).replicas(replicas).build();
    }
}
