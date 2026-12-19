package com.example.demo.repository.group;

/** 내 그룹 목록 한 줄 (인원 수 · 마지막 메시지 id 는 서브쿼리로 한 번에 조회) */
public record MyGroupRow(
        Long groupId,
        String name,
        String thumbnailUrl,
        Long lastReadMessageId,
        long memberCount,
        Long lastMessageId
) {
}
