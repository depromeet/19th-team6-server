package com.example.demo.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record ReissueRequest(
        @Schema(description = "로그인/재발급 시 받은 refreshToken")
        @NotBlank(message = "refreshToken은 필수입니다.")
        String refreshToken
) {
}
