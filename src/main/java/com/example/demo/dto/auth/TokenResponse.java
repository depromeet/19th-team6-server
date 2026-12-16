package com.example.demo.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;

public record TokenResponse(
        @Schema(description = "서버 accessToken (Authorization: Bearer 로 사용)")
        String accessToken,
        @Schema(description = "서버 refreshToken (재발급 시 사용, 재발급마다 새 값으로 교체됨)")
        String refreshToken
) {
}
