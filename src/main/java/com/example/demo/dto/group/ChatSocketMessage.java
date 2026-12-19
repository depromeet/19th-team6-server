package com.example.demo.dto.group;

import com.example.demo.service.group.event.ChatEventType;

/**
 * 웹소켓(/ws)으로 서버 → 앱에 보내는 메시지.
 * <ul>
 *     <li>MESSAGE: data 는 메시지 조회 API 의 항목({@link ChatMessageResponse})과 같고 isMine 은 받는 사람 기준</li>
 *     <li>SHOULD_I_BUY_UPDATED: data 는 {@link ShouldIBuyUpdatedData} (앱이 상세를 다시 조회)</li>
 * </ul>
 */
public record ChatSocketMessage(ChatEventType type, Long groupId, Object data) {

    public record ShouldIBuyUpdatedData(Long shouldIBuyId) {
    }
}
