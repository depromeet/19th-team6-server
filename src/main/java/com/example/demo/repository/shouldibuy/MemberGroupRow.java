package com.example.demo.repository.shouldibuy;

/** 살까말까가 올라온 그룹 중 회원이 속한 그룹 한 줄 */
public record MemberGroupRow(Long memberId, Long groupId, String name, String thumbnailUrl) {
}
