package com.example.demo.entity.group;

public enum MessageType {
    TEXT,
    /** 사진 (앨범 / 카메라) */
    IMAGE,
    /** 살까말까 공유 */
    ASK,
    /** 시스템: "서연님의 살까말까가 끝났어요 · 구매함" */
    ASK_RESULT,
    /** 내 소비 공유. 일일 소비 탭은 LedgerDaily 조회로 대체 가능해서 제거 검토 중 */
    RECORD
}
