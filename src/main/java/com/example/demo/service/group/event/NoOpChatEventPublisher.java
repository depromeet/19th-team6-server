package com.example.demo.service.group.event;

import org.springframework.stereotype.Component;

/** 실시간 전송을 붙이기 전까지 쓰는 빈 구현 */
@Component
public class NoOpChatEventPublisher implements ChatEventPublisher {

    @Override
    public void publishMessageCreated(ChatMessageCreatedEvent event) {
        // 실시간 전송은 이후 작업에서 구현한다.
    }
}
