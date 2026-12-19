package com.example.demo.client.apple;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * apple.* 설정.
 *
 * @param clientId identityToken 의 aud 로 들어오는 값 (iOS 앱 Bundle ID, 비밀 아님)
 * @param keysUri  Apple 공개키(JWKS) 조회 URI
 */
@Validated
@ConfigurationProperties(prefix = "apple")
public record AppleProperties(
        @NotBlank String clientId,
        @NotBlank String keysUri,
        @NotNull Duration connectTimeout,
        @NotNull Duration readTimeout
) {
}
