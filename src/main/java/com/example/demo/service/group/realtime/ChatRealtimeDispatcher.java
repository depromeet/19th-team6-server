package com.example.demo.service.group.realtime;

import com.example.demo.dto.group.ChatMessageResponse;
import com.example.demo.dto.group.ChatSocketMessage;
import com.example.demo.dto.group.ChatSocketMessage.ShouldIBuyUpdatedData;
import com.example.demo.entity.group.ChatMessage;
import com.example.demo.repository.group.ChatMessageRepository;
import com.example.demo.repository.group.GroupMemberRepository;
import com.example.demo.service.group.ChatMessageAssembler;
import com.example.demo.service.group.event.ChatEvent;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.socket.TextMessage;
import tools.jackson.databind.ObjectMapper;

/**
 * 이벤트 하나를 이 서버에 붙은 그룹 멤버들의 웹소켓으로 보낸다.
 * <ul>
 *     <li>이 서버에 연결이 하나도 없으면 DB 를 보지 않는다.</li>
 *     <li>보낼 때마다 그룹의 현재 멤버를 조회해서 그 안에 있는 연결에만 보낸다 (비멤버 · 나간 멤버 제외).</li>
 *     <li>MESSAGE 본문은 한 번만 조회 · 조립하고, 받는 사람마다 isMine 만 바꾼다 (JSON 도 내 것 / 남의 것 두 벌만 만든다).</li>
 *     <li>DB 조회는 짧은 읽기 전용 트랜잭션에서 끝내고, 소켓 전송은 커넥션을 반납한 뒤에 한다.</li>
 * </ul>
 */
@Slf4j
@Component
public class ChatRealtimeDispatcher {

    private final ChatSessionRegistry registry;
    private final GroupMemberRepository groupMemberRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final ChatMessageAssembler assembler;
    private final ObjectMapper objectMapper;
    private final TransactionTemplate readOnlyTx;

    public ChatRealtimeDispatcher(ChatSessionRegistry registry, GroupMemberRepository groupMemberRepository,
                                  ChatMessageRepository chatMessageRepository, ChatMessageAssembler assembler,
                                  ObjectMapper objectMapper, PlatformTransactionManager transactionManager) {
        this.registry = registry;
        this.groupMemberRepository = groupMemberRepository;
        this.chatMessageRepository = chatMessageRepository;
        this.assembler = assembler;
        this.objectMapper = objectMapper;
        this.readOnlyTx = new TransactionTemplate(transactionManager);
        this.readOnlyTx.setReadOnly(true);
    }

    public void dispatch(ChatEvent event) {
        if (registry.isEmpty()) {
            return;
        }
        Delivery delivery = readOnlyTx.execute(status -> prepare(event));
        if (delivery == null) {
            return;
        }
        Map<Boolean, TextMessage> payloads = new HashMap<>(2);
        for (Long recipientId : delivery.recipientIds()) {
            TextMessage payload = payloads.computeIfAbsent(delivery.isMine(recipientId),
                    mine -> toText(event, delivery.dataFor(recipientId)));
            registry.sessionsOf(recipientId).forEach(session -> session.send(payload));
        }
    }

    private Delivery prepare(ChatEvent event) {
        List<Long> recipientIds = groupMemberRepository.findMemberIdsByGroupId(event.groupId()).stream()
                .filter(registry::hasSessions)
                .toList();
        if (recipientIds.isEmpty()) {
            return null;
        }
        return switch (event.type()) {
            case MESSAGE -> chatMessageRepository.findWithSenderAndGroupById(event.id())
                    .filter(message -> message.getGroup().getId().equals(event.groupId()))
                    .map(message -> new Delivery(recipientIds, toResponse(message)))
                    .orElseGet(() -> {
                        log.debug("실시간 전송할 메시지가 없음 {}", event);
                        return null;
                    });
            case SHOULD_I_BUY_UPDATED -> new Delivery(recipientIds, null);
        };
    }

    private ChatMessageResponse toResponse(ChatMessage message) {
        return assembler.toResponses(List.of(message), message.getGroup(), null).get(0);
    }

    private TextMessage toText(ChatEvent event, Object data) {
        Object body = data != null ? data : new ShouldIBuyUpdatedData(event.id());
        return new TextMessage(objectMapper.writeValueAsString(new ChatSocketMessage(event.type(), event.groupId(), body)));
    }

    /** message 가 null 이면 SHOULD_I_BUY_UPDATED */
    private record Delivery(List<Long> recipientIds, ChatMessageResponse message) {

        boolean isMine(Long recipientId) {
            return message != null && message.forViewer(recipientId).isMine();
        }

        Object dataFor(Long recipientId) {
            return message == null ? null : message.forViewer(recipientId);
        }
    }
}
