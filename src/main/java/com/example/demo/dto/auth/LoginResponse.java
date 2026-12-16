package com.example.demo.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;

public record LoginResponse(
        @Schema(description = "서버 accessToken (Authorization: Bearer 로 사용)")
        String accessToken,
        @Schema(description = "서버 refreshToken (재발급 시 사용)")
        String refreshToken,
        @Schema(description = "이번 로그인으로 새로 가입된 회원이면 true")
        boolean isNewMember
) {

    public static LoginResponse of(TokenResponse tokens, boolean isNewMember) {
        return new LoginResponse(tokens.accessToken(), tokens.refreshToken(), isNewMember);
    }
}
