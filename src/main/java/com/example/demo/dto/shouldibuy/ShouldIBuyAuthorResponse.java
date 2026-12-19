package com.example.demo.dto.shouldibuy;

import com.example.demo.entity.member.Member;
import io.swagger.v3.oas.annotations.media.Schema;

public record ShouldIBuyAuthorResponse(
        @Schema(description = "회원 id", example = "7")
        Long memberId,
        @Schema(description = "닉네임", example = "뭉치")
        String nickname,
        @Schema(description = "프로필 이미지", nullable = true)
        String profileImageUrl
) {

    public static ShouldIBuyAuthorResponse from(Member member) {
        return new ShouldIBuyAuthorResponse(member.getId(), member.getNickname(), member.getProfileImageUrl());
    }
}
