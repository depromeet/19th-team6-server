package com.example.demo.entity.shouldibuy;

/**
 * 댓글 공개범위: 전체 / 멤버만.
 * MEMBERS_ONLY 댓글은 다른 그룹에서 보면 "비공개" (이름 · 본문을 가리는 건 응답 DTO 에서 처리).
 */
public enum CommentVisibility {
    ALL,
    MEMBERS_ONLY
}
