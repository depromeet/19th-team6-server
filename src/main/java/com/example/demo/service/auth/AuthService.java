package com.example.demo.service.auth;

import com.example.demo.client.kakao.KakaoApiClient;
import com.example.demo.client.kakao.KakaoUserResponse;
import com.example.demo.dto.auth.LoginResponse;
import com.example.demo.dto.auth.TokenResponse;
import com.example.demo.entity.auth.RefreshToken;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.Provider;
import com.example.demo.exception.auth.AuthErrorCode;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.security.jwt.JwtProvider;
import com.example.demo.repository.auth.RefreshTokenRepository;
import com.example.demo.repository.member.MemberRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class AuthService {

    private static final int NICKNAME_MAX_LENGTH = 30;
    private static final String DEFAULT_NICKNAME_PREFIX = "사용자";

    private final KakaoApiClient kakaoApiClient;
    private final MemberRepository memberRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtProvider jwtProvider;

    /**
     * 카카오 accessToken 으로 카카오 회원을 확인하고, 회원 조회(없으면 가입) 후 서버 토큰을 발급한다.
     */
    @Transactional
    public LoginResponse kakaoLogin(String kakaoAccessToken) {
        KakaoUserResponse kakaoUser = kakaoApiClient.getUserInfo(kakaoAccessToken);
        String providerId = String.valueOf(kakaoUser.id());

        Optional<Member> existingMember = memberRepository.findByProviderAndProviderId(Provider.KAKAO, providerId);
        boolean isNewMember = existingMember.isEmpty();
        Member member = existingMember.orElseGet(() -> memberRepository.save(
                Member.create(Provider.KAKAO, providerId, resolveNickname(kakaoUser.nickname()),
                        kakaoUser.profileImageUrl())
        ));

        return LoginResponse.of(issueTokens(member.getId()), isNewMember);
    }

    /**
     * Refresh Token 을 검증하고 Access/Refresh Token 을 모두 새로 발급한다 (Refresh Token Rotation).
     */
    @Transactional
    public TokenResponse reissue(String refreshToken) {
        Long memberId = jwtProvider.getMemberIdFromRefreshToken(refreshToken)
                .orElseThrow(() -> new BusinessException(AuthErrorCode.INVALID_REFRESH_TOKEN));

        RefreshToken savedToken = refreshTokenRepository.findByMemberId(memberId)
                .orElseThrow(() -> new BusinessException(AuthErrorCode.INVALID_REFRESH_TOKEN));

        if (!isSameToken(savedToken.getToken(), refreshToken)) {
            throw new BusinessException(AuthErrorCode.INVALID_REFRESH_TOKEN);
        }

        return issueTokens(memberId);
    }

    private TokenResponse issueTokens(Long memberId) {
        String accessToken = jwtProvider.createAccessToken(memberId);
        String refreshToken = jwtProvider.createRefreshToken(memberId);
        LocalDateTime expiresAt = LocalDateTime.now().plus(jwtProvider.getRefreshTokenExpiration());

        refreshTokenRepository.findByMemberId(memberId)
                .ifPresentOrElse(
                        saved -> saved.rotate(refreshToken, expiresAt),
                        () -> refreshTokenRepository.save(RefreshToken.create(memberId, refreshToken, expiresAt))
                );

        return new TokenResponse(accessToken, refreshToken);
    }

    private String resolveNickname(String kakaoNickname) {
        if (!StringUtils.hasText(kakaoNickname)) {
            return DEFAULT_NICKNAME_PREFIX + ThreadLocalRandom.current().nextInt(1000, 10000);
        }
        String nickname = kakaoNickname.strip();
        return nickname.length() > NICKNAME_MAX_LENGTH ? nickname.substring(0, NICKNAME_MAX_LENGTH) : nickname;
    }

    private boolean isSameToken(String saved, String requested) {
        return MessageDigest.isEqual(
                saved.getBytes(StandardCharsets.UTF_8),
                requested.getBytes(StandardCharsets.UTF_8)
        );
    }
}
