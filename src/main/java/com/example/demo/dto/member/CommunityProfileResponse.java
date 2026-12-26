package com.example.demo.dto.member;

import io.swagger.v3.oas.annotations.media.Schema;

public record CommunityProfileResponse(
        @Schema(description = "커뮤니티 닉네임", example = "절약왕뭉치")
        String communityNickname
) {
}
