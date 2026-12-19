package com.example.demo.global.security.jwt;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;
import javax.crypto.SecretKey;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * Access / Refresh Token 발급 및 검증 (HS256, subject = memberId, type claim 으로 토큰 종류 구분).
 */
@Slf4j
@Component
public class JwtProvider {

    private static final String TOKEN_TYPE_CLAIM = "type";

    private final SecretKey secretKey;
    private final Duration accessTokenExpiration;
    private final Duration refreshTokenExpiration;

    public JwtProvider(JwtProperties properties) {
        // 키가 256bit(32byte) 미만이면 WeakKeyException 으로 기동 실패 → 약한 키 운영 방지
        this.secretKey = Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8));
        this.accessTokenExpiration = properties.accessTokenExpiration();
        this.refreshTokenExpiration = properties.refreshTokenExpiration();
    }

    public String createAccessToken(Long memberId) {
        return createToken(memberId, TokenType.ACCESS, accessTokenExpiration);
    }

    public String createRefreshToken(Long memberId) {
        return createToken(memberId, TokenType.REFRESH, refreshTokenExpiration);
    }

    public Duration getRefreshTokenExpiration() {
        return refreshTokenExpiration;
    }

    /**
     * 유효한 Access Token 이면 memberId, 서명 불일치/만료/형식 오류/타입 불일치면 empty.
     */
    public Optional<Long> getMemberIdFromAccessToken(String token) {
        return getMemberId(token, TokenType.ACCESS);
    }

    /**
     * 유효한 Refresh Token 이면 memberId, 서명 불일치/만료/형식 오류/타입 불일치면 empty.
     */
    public Optional<Long> getMemberIdFromRefreshToken(String token) {
        return getMemberId(token, TokenType.REFRESH);
    }

    private String createToken(Long memberId, TokenType type, Duration expiration) {
        Instant now = Instant.now();

        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(String.valueOf(memberId))
                .claim(TOKEN_TYPE_CLAIM, type.name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(expiration)))
                .signWith(secretKey, Jwts.SIG.HS256)
                .compact();
    }

    /**
     * 유효한 Access Token 이면 memberId 와 만료 시각 (웹소켓 연결을 만료 시각에 끊는 데 쓴다).
     */
    public Optional<AccessToken> parseAccessToken(String token) {
        return parse(token, TokenType.ACCESS)
                .map(claims -> new AccessToken(Long.valueOf(claims.getSubject()), claims.getExpiration().toInstant()));
    }

    public record AccessToken(Long memberId, Instant expiresAt) {
    }

    private Optional<Long> getMemberId(String token, TokenType expectedType) {
        return parse(token, expectedType).map(claims -> Long.valueOf(claims.getSubject()));
    }

    private Optional<Claims> parse(String token, TokenType expectedType) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(secretKey)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            if (!expectedType.name().equals(claims.get(TOKEN_TYPE_CLAIM, String.class))) {
                return Optional.empty();
            }
            Long.valueOf(claims.getSubject()); // subject 가 숫자가 아니면 NumberFormatException → empty
            return Optional.of(claims);
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("Invalid JWT: {}", e.getMessage());
            return Optional.empty();
        }
    }
}
