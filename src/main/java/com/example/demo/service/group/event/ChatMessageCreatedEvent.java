package com.example.demo.service.group.event;

import com.example.demo.entity.group.MessageType;

/** 채팅 메시지가 저장됨 (커밋 후 ChatEventPublisher 로 전달) */
public record ChatMessageCreatedEvent(Long groupId, Long messageId, MessageType type, Long senderId) {
}
