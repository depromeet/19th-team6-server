package com.example.demo.service.group.event;

/**
 * 이벤트를 실제로 전달하는 곳. CHAT_BROKER 설정으로 하나만 등록된다.
 * <ul>
 *     <li>memory(기본): 이 서버에 붙은 웹소켓으로 바로 보낸다 (서버 1대용).</li>
 *     <li>kafka: 토픽에 올리고, 모든 인스턴스가 받아서 자기 웹소켓으로 보낸다.</li>
 * </ul>
 * {@link AsyncChatEventPublisher} 의 작업 스레드에서 그룹별로 순서대로 호출된다.
 */
public interface ChatEventBroker {

    void send(ChatEvent event);
}
