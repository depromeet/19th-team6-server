package com.example.demo.client.apple;

import com.example.demo.exception.auth.AuthErrorCode;
import com.example.demo.global.exception.BusinessException;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwsHeader;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.LocatorAdapter;
import java.security.Key;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Map;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Sign in with Apple identityToken(JWT)을 검증하고 사용자 식별자(sub)를 반환한다.
 * <ul>
 *     <li>서명: Apple JWKS 공개키 중 헤더 kid 에 해당하는 키로 RS256 검증</li>
 *     <li>클레임: iss = https://appleid.apple.com, aud = apple.client-id, exp</li>
 * </ul>
 * 공개키는 메모리에 캐싱하고, kid 를 캐시에서 못 찾으면 키 교체로 보고 JWKS 를 다시 받는다.
 * 단, 가짜 kid 반복 요청으로 Apple 호출이 폭주하지 않도록 kid 미스로 인한 재조회는 최소 {@link #REFETCH_INTERVAL} 간격으로 제한한다.
 */
@Slf4j
@Component
public class AppleTokenVerifier {

    static final String APPLE_ISSUER = "https://appleid.apple.com";
    static final Duration REFETCH_INTERVAL = Duration.ofMinutes(1);

    private static final String ALLOWED_ALGORITHM = "RS256";
    private static final int MAX_TOKEN_LENGTH = 4096;
    // JWS compact 형식(base64url 3파트). 이 외 문자가 있으면 파싱 예외 메시지 등에 토큰 원문이 남지 않도록 미리 거부
    private static final Pattern JWS_FORMAT = Pattern.compile("^[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+$");

    private final AppleJwksClient jwksClient;
    private final Clock clock;
    private final JwtParser parser;

    private volatile Map<String, RSAPublicKey> cachedKeys = Map.of();
    private volatile Instant lastRefetchAt;

    @Autowired
    public AppleTokenVerifier(AppleProperties properties, AppleJwksClient jwksClient) {
        this(properties, jwksClient, Clock.systemUTC());
    }

    AppleTokenVerifier(AppleProperties properties, AppleJwksClient jwksClient, Clock clock) {
        this.jwksClient = jwksClient;
        this.clock = clock;
        this.parser = Jwts.parser()
                .keyLocator(new AppleKeyLocator())
                .requireIssuer(APPLE_ISSUER)
                .requireAudience(properties.clientId())
                .clock(() -> Date.from(clock.instant()))
                .build();
    }

    /**
     * @return Apple 사용자 고유 식별자(sub)
     */
    public String verify(String identityToken) {
        if (identityToken == null || identityToken.length() > MAX_TOKEN_LENGTH
                || !JWS_FORMAT.matcher(identityToken).matches()) {
            throw new BusinessException(AuthErrorCode.INVALID_APPLE_TOKEN);
        }

        Claims claims;
        try {
            claims = parser.parseSignedClaims(identityToken).getPayload();
        } catch (JwtException | IllegalArgumentException e) {
            // 예외 메시지에 클레임 값이 포함될 수 있어 타입만 남긴다
            log.info("Invalid Apple identity token: {}", e.getClass().getSimpleName());
            throw new BusinessException(AuthErrorCode.INVALID_APPLE_TOKEN);
        }

        String sub = claims.getSubject();
        if (!StringUtils.hasText(sub)) {
            throw new BusinessException(AuthErrorCode.INVALID_APPLE_TOKEN);
        }
        return sub;
    }

    private RSAPublicKey findKey(String kid) {
        RSAPublicKey key = cachedKeys.get(kid);
        if (key != null) {
            return key;
        }
        return refetchAndFind(kid);
    }

    private synchronized RSAPublicKey refetchAndFind(String kid) {
        // 대기 중 다른 스레드가 이미 갱신했을 수 있음
        RSAPublicKey key = cachedKeys.get(kid);
        if (key != null) {
            return key;
        }

        if (cachedKeys.isEmpty()) {
            // 최초 로딩(또는 이전 로딩 실패)은 제한하지 않는다
            cachedKeys = jwksClient.fetchKeys();
            return cachedKeys.get(kid);
        }

        Instant now = clock.instant();
        if (lastRefetchAt != null && now.isBefore(lastRefetchAt.plus(REFETCH_INTERVAL))) {
            return null;
        }
        lastRefetchAt = now;
        cachedKeys = jwksClient.fetchKeys();
        return cachedKeys.get(kid);
    }

    private class AppleKeyLocator extends LocatorAdapter<Key> {

        @Override
        protected Key locate(JwsHeader header) {
            if (!ALLOWED_ALGORITHM.equals(header.getAlgorithm())) {
                throw new UnsupportedAppleTokenException("Unsupported algorithm");
            }
            String kid = header.getKeyId();
            if (!StringUtils.hasText(kid)) {
                throw new UnsupportedAppleTokenException("Missing kid");
            }
            RSAPublicKey key = findKey(kid);
            if (key == null) {
                throw new UnsupportedAppleTokenException("Unknown kid");
            }
            return key;
        }
    }

    private static class UnsupportedAppleTokenException extends JwtException {

        UnsupportedAppleTokenException(String message) {
            super(message);
        }
    }
}
