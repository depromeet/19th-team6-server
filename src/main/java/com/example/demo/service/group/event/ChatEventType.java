package com.example.demo.service.group.event;

/** 실시간으로 보내는 이벤트 종류 (웹소켓 payload 의 type) */
public enum ChatEventType {
    /** 새 채팅 메시지 */
    MESSAGE,
    /** 공유된 살까말까의 투표 · 결정 · 수정 · 삭제 */
    SHOULD_I_BUY_UPDATED
}
