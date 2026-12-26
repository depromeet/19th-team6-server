package com.example.demo.dto.member;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record CommunityProfileRequest(
        @Schema(description = "커뮤니티 닉네임 (1~10자, 한글 · 영어 · 숫자, 공백 불가)", example = "절약왕뭉치")
        @NotNull(message = "닉네임을 입력해 주세요.")
        @Pattern(regexp = "^[가-힣a-zA-Z0-9]{1,10}$", message = "닉네임은 공백 없이 한글, 영어, 숫자 1~10자로 입력해 주세요.")
        String communityNickname
) {
}
