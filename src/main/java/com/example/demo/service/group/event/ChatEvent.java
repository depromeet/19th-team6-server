package com.example.demo.service.group.event;

/**
 * 그룹 하나에 보낼 실시간 이벤트. 카프카 메시지 값으로도 쓰여서 id 만 담는다 (본문은 받는 쪽에서 조회).
 *
 * @param id MESSAGE 면 메시지 id, SHOULD_I_BUY_UPDATED 면 살까말까 id
 */
public record ChatEvent(ChatEventType type, Long groupId, Long id) {

    public static ChatEvent message(Long groupId, Long messageId) {
        return new ChatEvent(ChatEventType.MESSAGE, groupId, messageId);
    }

    public static ChatEvent shouldIBuyUpdated(Long groupId, Long shouldIBuyId) {
        return new ChatEvent(ChatEventType.SHOULD_I_BUY_UPDATED, groupId, shouldIBuyId);
    }
}
