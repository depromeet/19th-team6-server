package com.example.demo.global.security.jwt;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class JwtProviderTest {

    private static final String SECRET = "test-only-dummy-jwt-secret-not-for-production-0123456789";

    private final JwtProvider jwtProvider =
            new JwtProvider(new JwtProperties(SECRET, Duration.ofHours(1), Duration.ofDays(14)));

    @Test
    void access_토큰에서_memberId를_꺼낼_수_있다() {
        String token = jwtProvider.createAccessToken(1L);

        assertThat(jwtProvider.getMemberIdFromAccessToken(token)).contains(1L);
    }

    @Test
    void refresh_토큰에서_memberId를_꺼낼_수_있다() {
        String token = jwtProvider.createRefreshToken(1L);

        assertThat(jwtProvider.getMemberIdFromRefreshToken(token)).contains(1L);
    }

    @Test
    void 토큰_타입이_다르면_검증에_실패한다() {
        String accessToken = jwtProvider.createAccessToken(1L);
        String refreshToken = jwtProvider.createRefreshToken(1L);

        assertThat(jwtProvider.getMemberIdFromRefreshToken(accessToken)).isEmpty();
        assertThat(jwtProvider.getMemberIdFromAccessToken(refreshToken)).isEmpty();
    }

    @Test
    void 다른_키로_서명된_토큰은_검증에_실패한다() {
        JwtProvider otherProvider = new JwtProvider(new JwtProperties(
                "another-test-only-dummy-secret-for-signature-check-9876543210",
                Duration.ofHours(1), Duration.ofDays(14)));
        String token = otherProvider.createAccessToken(1L);

        assertThat(jwtProvider.getMemberIdFromAccessToken(token)).isEmpty();
    }

    @Test
    void 만료된_토큰은_검증에_실패한다() {
        JwtProvider expiredProvider =
                new JwtProvider(new JwtProperties(SECRET, Duration.ofSeconds(-1), Duration.ofSeconds(-1)));

        assertThat(jwtProvider.getMemberIdFromAccessToken(expiredProvider.createAccessToken(1L))).isEmpty();
        assertThat(jwtProvider.getMemberIdFromRefreshToken(expiredProvider.createRefreshToken(1L))).isEmpty();
    }

    @Test
    void 형식이_잘못된_토큰은_검증에_실패한다() {
        assertThat(jwtProvider.getMemberIdFromAccessToken("not-a-jwt")).isEmpty();
    }
}
