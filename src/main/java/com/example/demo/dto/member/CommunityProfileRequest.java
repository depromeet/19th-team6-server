package com.example.demo.dto.member;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record CommunityProfileRequest(
        @Schema(description = "커뮤니티 닉네임 (1~10자, 한글(자음 · 모음 포함) · 영어 · 숫자, 공백 · 특수문자 불가)", example = "절약왕뭉치")
        @NotNull(message = NicknameRules.REQUIRED_MESSAGE)
        @Pattern(regexp = NicknameRules.PATTERN, message = NicknameRules.PATTERN_MESSAGE)
        String communityNickname
) {
}
