package com.example.demo.entity.group;

public enum MessageType {
    TEXT,
    /** 사진 (앨범 / 카메라) */
    IMAGE,
    /** 살까말까 공유 */
    SHOULD_I_BUY,
    /** 시스템: "서연님의 살까말까가 끝났어요 · 구매함" */
    SHOULD_I_BUY_RESULT,
    /** 내 소비 공유 카드. 담긴 내역은 ChatMessageTransaction */
    TRANSACTION
}
