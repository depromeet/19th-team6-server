package com.example.demo.client.kakao;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * kakao.* 설정.
 */
@Validated
@ConfigurationProperties(prefix = "kakao")
public record KakaoProperties(
        @NotBlank String userInfoUri,
        @NotNull Duration connectTimeout,
        @NotNull Duration readTimeout
) {
}
