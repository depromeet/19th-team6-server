package com.example.demo.service.group;

import com.example.demo.entity.group.ChatMessage;
import com.example.demo.repository.group.ChatMessageRepository;
import com.example.demo.service.group.event.ChatMessageCreatedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 채팅 메시지 저장은 모두 여기를 거친다 (일반 메시지, 소비 공유, 월말결산, 살까말까 카드, 시스템 메시지).
 * 저장과 함께 이벤트를 발행해서 커밋 후 ChatEventPublisher 가 호출되게 한다.
 */
@Component
@RequiredArgsConstructor
public class ChatMessageRecorder {

    private final ChatMessageRepository chatMessageRepository;
    private final ApplicationEventPublisher eventPublisher;

    /** 호출하는 쪽의 트랜잭션 안에서 저장해야 한다. */
    @Transactional(propagation = Propagation.MANDATORY)
    public ChatMessage record(ChatMessage message) {
        ChatMessage saved = chatMessageRepository.save(message);
        eventPublisher.publishEvent(new ChatMessageCreatedEvent(saved.getGroup().getId(), saved.getId(),
                saved.getType(), saved.getSender().getId()));
        return saved;
    }
}
