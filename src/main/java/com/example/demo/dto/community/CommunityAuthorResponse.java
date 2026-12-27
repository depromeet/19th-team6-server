package com.example.demo.dto.community;

import com.example.demo.entity.member.Member;
import io.swagger.v3.oas.annotations.media.Schema;

public record CommunityAuthorResponse(
        @Schema(description = "회원 id", example = "7")
        Long memberId,
        @Schema(description = "커뮤니티 닉네임", example = "절약왕뭉치")
        String communityNickname,
        @Schema(description = "프로필 이미지", nullable = true)
        String profileImageUrl
) {

    public static CommunityAuthorResponse from(Member member) {
        return new CommunityAuthorResponse(member.getId(), member.displayCommunityNickname(),
                member.getProfileImageUrl());
    }
}
