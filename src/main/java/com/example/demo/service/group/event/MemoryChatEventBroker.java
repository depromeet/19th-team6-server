package com.example.demo.service.group.event;

import com.example.demo.service.group.realtime.ChatRealtimeDispatcher;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** CHAT_BROKER=memory (기본): 카프카 없이 이 서버의 웹소켓으로 바로 보낸다. */
@Component
@ConditionalOnProperty(name = "chat.broker", havingValue = "memory", matchIfMissing = true)
@RequiredArgsConstructor
public class MemoryChatEventBroker implements ChatEventBroker {

    private final ChatRealtimeDispatcher dispatcher;

    @Override
    public void send(ChatEvent event) {
        dispatcher.dispatch(event);
    }
}
