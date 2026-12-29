package com.example.demo.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;

public record LoginResponse(
        @Schema(description = "서버 accessToken (Authorization: Bearer 로 사용)")
        String accessToken,
        @Schema(description = "서버 refreshToken (재발급 시 사용)")
        String refreshToken,
        @Schema(description = "온보딩(약관 동의 + 닉네임 설정)을 아직 끝내지 않은 회원이면 true. true 면 온보딩 화면으로 보낸다")
        boolean isNewMember
) {

    public static LoginResponse of(TokenResponse tokens, boolean isNewMember) {
        return new LoginResponse(tokens.accessToken(), tokens.refreshToken(), isNewMember);
    }
}
