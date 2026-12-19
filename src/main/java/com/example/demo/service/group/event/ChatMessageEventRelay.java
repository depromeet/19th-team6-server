package com.example.demo.service.group.event;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 이벤트를 만든 트랜잭션이 커밋된 뒤에만 ChatEventPublisher 를 호출한다 (롤백되면 호출하지 않음).
 * 발행이 실패해도 이미 커밋된 요청은 성공으로 끝나야 하므로 예외는 로그만 남긴다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ChatMessageEventRelay {

    private final ChatEventPublisher chatEventPublisher;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onMessageCreated(ChatMessageCreatedEvent event) {
        publish(ChatEvent.message(event.groupId(), event.messageId()));
    }

    /** 공유된 그룹마다 하나씩 */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onShouldIBuyUpdated(ShouldIBuyUpdatedEvent event) {
        event.groupIds().stream().sorted()
                .forEach(groupId -> publish(ChatEvent.shouldIBuyUpdated(groupId, event.shouldIBuyId())));
    }

    private void publish(ChatEvent event) {
        try {
            chatEventPublisher.publish(event);
        } catch (RuntimeException e) {
            log.warn("채팅 이벤트 발행 실패 {}", event, e);
        }
    }
}
