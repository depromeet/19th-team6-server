package com.example.demo.service.group.event;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** 메시지를 저장한 트랜잭션이 커밋된 뒤에만 ChatEventPublisher 를 호출한다 (롤백되면 호출하지 않음). */
@Component
@RequiredArgsConstructor
public class ChatMessageEventRelay {

    private final ChatEventPublisher chatEventPublisher;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onMessageCreated(ChatMessageCreatedEvent event) {
        chatEventPublisher.publishMessageCreated(event);
    }
}
