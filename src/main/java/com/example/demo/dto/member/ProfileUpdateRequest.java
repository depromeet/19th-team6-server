package com.example.demo.dto.member;

import com.example.demo.dto.shouldibuy.UrlRules;
import com.example.demo.global.validation.UploadedImageUrl;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** 기존 회원의 닉네임(카카오 닉네임, "사용자1234")은 규칙에 안 맞아도 그대로 두고, 수정할 때만 검사한다. */
public record ProfileUpdateRequest(
        @Schema(description = "닉네임 (1~10자, 한글(자음 · 모음 포함) · 영어 · 숫자, 공백 · 특수문자 불가)", example = "뭉치")
        @NotNull(message = NicknameRules.REQUIRED_MESSAGE)
        @Pattern(regexp = NicknameRules.PATTERN, message = NicknameRules.PATTERN_MESSAGE)
        String nickname,

        @Schema(description = "프로필 사진 URL (사진 업로드 API 로 받은 imageUrl, purpose=PROFILE). null 이면 기본 이미지",
                nullable = true)
        @Size(max = UrlRules.MAX_LENGTH, message = UrlRules.LENGTH_MESSAGE)
        @Pattern(regexp = UrlRules.PATTERN, message = UrlRules.PATTERN_MESSAGE)
        @UploadedImageUrl
        String profileImageUrl
) {
}
