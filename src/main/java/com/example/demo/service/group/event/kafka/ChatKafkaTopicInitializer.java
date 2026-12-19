package com.example.demo.service.group.event.kafka;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.stereotype.Component;

/**
 * 토픽 생성. KafkaAdmin 의 기동 시 자동 생성(spring.kafka.admin.auto-create)은 브로커가 꺼져 있으면 기동을 수십 초 막으므로 끄고,
 * 기동이 끝난 뒤 별도 스레드에서 성공할 때까지 일정 간격으로 다시 시도한다.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "chat.broker", havingValue = "kafka")
public class ChatKafkaTopicInitializer implements DisposableBean {

    private final KafkaAdmin kafkaAdmin;
    private final long retryIntervalSeconds;
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "chat-kafka-topic");
        thread.setDaemon(true);
        return thread;
    });

    public ChatKafkaTopicInitializer(KafkaAdmin kafkaAdmin,
                                     @Value("${chat.kafka.topic-retry-interval-seconds:30}") long retryIntervalSeconds) {
        this.kafkaAdmin = kafkaAdmin;
        this.retryIntervalSeconds = retryIntervalSeconds;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        scheduler.execute(this::tryCreate);
    }

    private void tryCreate() {
        boolean done;
        try {
            done = kafkaAdmin.initialize();
        } catch (RuntimeException e) {
            done = false;
        }
        if (!done) {
            log.warn("카프카 토픽 확인 실패, {}초 후 다시 시도", retryIntervalSeconds);
            scheduler.schedule(this::tryCreate, retryIntervalSeconds, TimeUnit.SECONDS);
        }
    }

    @Override
    public void destroy() {
        scheduler.shutdownNow();
    }
}
