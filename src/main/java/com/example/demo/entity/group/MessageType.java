package com.example.demo.entity.group;

/**
 * 채팅 메시지 종류. 시스템 메시지(GROUP_CREATED, MEMBER_JOINED, MEMBER_LEFT)는 content 가 null 이고,
 * 문구는 클라이언트가 type 과 sender 닉네임으로 조합한다.
 */
public enum MessageType {
    TEXT,
    /** 사진 (앨범 / 카메라) */
    IMAGE,
    /** 살까말까 공유 */
    SHOULD_I_BUY,
    /** 내 소비 공유 카드. 담긴 내역은 ChatMessageTransaction */
    TRANSACTION,
    /** 월말결산 공유 카드. recapMonth, recapSavedAmount 를 채운다 */
    MONTHLY_RECAP,
    /** 시스템: "OO님이 방을 만들었어요" (sender = 만든 사람) */
    GROUP_CREATED,
    /** 시스템: "OO님이 들어왔어요" (sender = 들어온 사람) */
    MEMBER_JOINED,
    /** 시스템: "OO님이 나갔어요" (sender = 나간 사람) */
    MEMBER_LEFT;

    public boolean isSystem() {
        return this == GROUP_CREATED || this == MEMBER_JOINED || this == MEMBER_LEFT;
    }
}
