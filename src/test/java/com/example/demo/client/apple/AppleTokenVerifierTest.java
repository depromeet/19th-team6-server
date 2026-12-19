package com.example.demo.client.apple;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.example.demo.exception.auth.AuthErrorCode;
import com.example.demo.global.exception.BusinessException;
import io.jsonwebtoken.Jwts;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.Map;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AppleTokenVerifierTest {

    private static final String CLIENT_ID = "com.dpm19th6team.moongchi";
    private static final String KID = "test-kid";
    private static final String SUB = "001234.abcdef0123456789.0123";

    private static KeyPair appleKeyPair;
    private static KeyPair attackerKeyPair;

    private AppleJwksClient jwksClient;
    private MutableClock clock;
    private AppleTokenVerifier verifier;

    @BeforeAll
    static void generateKeys() throws NoSuchAlgorithmException {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        appleKeyPair = generator.generateKeyPair();
        attackerKeyPair = generator.generateKeyPair();
    }

    @BeforeEach
    void setUp() {
        jwksClient = mock(AppleJwksClient.class);
        clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        verifier = new AppleTokenVerifier(
                new AppleProperties(CLIENT_ID, "http://unused", Duration.ofSeconds(1), Duration.ofSeconds(1)),
                jwksClient, clock);
        given(jwksClient.fetchKeys()).willReturn(keys(KID));
    }

    @Test
    void 정상_토큰이면_sub를_반환한다() {
        assertThat(verifier.verify(token(builder()))).isEqualTo(SUB);
    }

    @Test
    void 공개키는_캐싱되어_JWKS를_매번_호출하지_않는다() {
        verifier.verify(token(builder()));
        verifier.verify(token(builder()));

        verify(jwksClient, times(1)).fetchKeys();
    }

    @Test
    void 다른_키로_서명된_위조_토큰이면_INVALID_APPLE_TOKEN() {
        String forged = builder().signWith(attackerKeyPair.getPrivate(), Jwts.SIG.RS256).compact();

        assertInvalid(forged);
    }

    @Test
    void 만료된_토큰이면_INVALID_APPLE_TOKEN() {
        Instant now = clock.instant();
        String expired = token(builder()
                .issuedAt(Date.from(now.minusSeconds(600)))
                .expiration(Date.from(now.minusSeconds(1))));

        assertInvalid(expired);
    }

    @Test
    void iss가_다르면_INVALID_APPLE_TOKEN() {
        assertInvalid(token(builder().issuer("https://evil.example.com")));
    }

    @Test
    void aud가_다르면_INVALID_APPLE_TOKEN() {
        assertInvalid(token(builder("com.other.app")));
    }

    @Test
    void sub가_없으면_INVALID_APPLE_TOKEN() {
        assertInvalid(token(builder().subject(null)));
    }

    @Test
    void RS256이_아닌_HMAC_서명_토큰이면_INVALID_APPLE_TOKEN() {
        SecretKey hmacKey = Jwts.SIG.HS256.key().build();
        String hmacToken = builder().signWith(hmacKey, Jwts.SIG.HS256).compact();

        assertInvalid(hmacToken);
    }

    @Test
    void 서명이_없는_토큰이면_INVALID_APPLE_TOKEN() {
        String unsigned = builder().compact() + "signature";

        assertInvalid(unsigned);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "not-a-jwt", "secret-a.secret-b", "secret.token.value\n",
            "secret.token.val ue", "secret.token.value.extra", "secret.tok+en.value"})
    void JWT_형식이_아니거나_허용되지_않은_문자가_있으면_토큰_원문_없이_거부하고_JWKS를_호출하지_않는다(String token) {
        assertThatThrownBy(() -> verifier.verify(token))
                .isInstanceOf(BusinessException.class)
                .hasMessageNotContaining("secret")
                .extracting("errorCode").isEqualTo(AuthErrorCode.INVALID_APPLE_TOKEN);
        verify(jwksClient, never()).fetchKeys();
    }

    @Test
    void 캐시에_없는_kid면_JWKS를_한_번_다시_받아_검증한다_키_교체() {
        verifier.verify(token(builder()));
        given(jwksClient.fetchKeys()).willReturn(keys(KID, "rotated-kid"));

        String rotated = token(builder().header().keyId("rotated-kid").and());

        assertThat(verifier.verify(rotated)).isEqualTo(SUB);
        verify(jwksClient, times(2)).fetchKeys();
    }

    @Test
    void 다시_받아도_kid가_없으면_INVALID_APPLE_TOKEN이고_추가_호출은_한_번뿐이다() {
        verifier.verify(token(builder()));

        assertInvalid(token(builder().header().keyId("unknown-kid").and()));
        verify(jwksClient, times(2)).fetchKeys();
    }

    @Test
    void kid_미스로_인한_재조회는_1분에_한_번으로_제한된다() {
        verifier.verify(token(builder()));                                   // 최초 로딩 (1회)
        assertInvalid(token(builder().header().keyId("fake-1").and()));       // 재조회 (2회)

        clock.advance(Duration.ofSeconds(59));
        assertInvalid(token(builder().header().keyId("fake-2").and()));       // 1분 이내 → 재조회 없이 거부
        assertInvalid(token(builder().header().keyId("fake-3").and()));
        verify(jwksClient, times(2)).fetchKeys();

        assertThat(verifier.verify(token(builder()))).isEqualTo(SUB);        // 캐시된 kid 는 계속 정상 검증

        clock.advance(Duration.ofSeconds(1));                                // 1분 경과 → 다시 재조회 허용
        given(jwksClient.fetchKeys()).willReturn(keys(KID, "fake-4"));
        assertThat(verifier.verify(token(builder().header().keyId("fake-4").and()))).isEqualTo(SUB);
        verify(jwksClient, times(3)).fetchKeys();
    }

    @Test
    void JWKS_조회에_실패하면_APPLE_API_ERROR() {
        given(jwksClient.fetchKeys()).willThrow(new BusinessException(AuthErrorCode.APPLE_API_ERROR));

        assertThatThrownBy(() -> verifier.verify(token(builder())))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(AuthErrorCode.APPLE_API_ERROR);
    }

    private io.jsonwebtoken.JwtBuilder builder() {
        return builder(CLIENT_ID);
    }

    private io.jsonwebtoken.JwtBuilder builder(String audience) {
        Instant now = clock.instant();
        return Jwts.builder()
                .header().keyId(KID).and()
                .issuer(AppleTokenVerifier.APPLE_ISSUER)
                .audience().add(audience).and()
                .subject(SUB)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(600)));
    }

    private String token(io.jsonwebtoken.JwtBuilder builder) {
        return builder.signWith(appleKeyPair.getPrivate(), Jwts.SIG.RS256).compact();
    }

    private Map<String, RSAPublicKey> keys(String... kids) {
        RSAPublicKey publicKey = (RSAPublicKey) appleKeyPair.getPublic();
        Map<String, RSAPublicKey> keys = new java.util.HashMap<>();
        for (String kid : kids) {
            keys.put(kid, publicKey);
        }
        return keys;
    }

    private void assertInvalid(String token) {
        assertThatThrownBy(() -> verifier.verify(token))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(AuthErrorCode.INVALID_APPLE_TOKEN);
    }

    private static class MutableClock extends Clock {

        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
