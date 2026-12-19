package com.example.demo.service.group.event;

/**
 * 채팅 메시지를 실시간으로 내보내는 통로 (WebSocket / 푸시 등). 메시지를 저장한 트랜잭션이 커밋된 뒤에만 호출된다.
 * 실시간 전송은 아직 없어서 {@link NoOpChatEventPublisher} 가 기본 구현이다.
 */
public interface ChatEventPublisher {

    void publishMessageCreated(ChatMessageCreatedEvent event);
}
