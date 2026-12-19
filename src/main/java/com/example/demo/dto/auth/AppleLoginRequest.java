package com.example.demo.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record AppleLoginRequest(
        @Schema(description = "Sign in with Apple 로 받은 identityToken (JWT)")
        @NotBlank(message = "애플 identityToken은 필수입니다.")
        String identityToken
) {
}
