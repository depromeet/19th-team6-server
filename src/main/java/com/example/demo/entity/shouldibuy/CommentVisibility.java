package com.example.demo.entity.shouldibuy;

/**
 * 댓글 공개범위: 전체 / 멤버만. 가리는 처리(이름 · 본문 "비공개")는 응답 DTO 에서 한다.
 */
public enum CommentVisibility {
    ALL,
    MEMBERS_ONLY
}
