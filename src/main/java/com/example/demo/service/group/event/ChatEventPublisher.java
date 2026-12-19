package com.example.demo.service.group.event;

/**
 * 실시간 이벤트를 내보내는 통로. 이벤트를 만든 트랜잭션이 커밋된 뒤에만 호출된다.
 * 구현({@link AsyncChatEventPublisher})은 호출한 스레드를 붙잡지 않고 바로 돌아와야 한다.
 */
public interface ChatEventPublisher {

    void publish(ChatEvent event);
}
