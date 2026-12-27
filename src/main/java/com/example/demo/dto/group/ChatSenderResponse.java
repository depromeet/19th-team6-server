package com.example.demo.dto.group;

import com.example.demo.entity.member.Member;
import io.swagger.v3.oas.annotations.media.Schema;

public record ChatSenderResponse(
        @Schema(description = "회원 id", example = "7")
        Long memberId,
        @Schema(description = "닉네임", example = "뭉치")
        String nickname,
        @Schema(description = "프로필 이미지", nullable = true)
        String profileImageUrl
) {

    public static ChatSenderResponse from(Member member) {
        return new ChatSenderResponse(member.getId(), member.displayNickname(), member.getProfileImageUrl());
    }
}
