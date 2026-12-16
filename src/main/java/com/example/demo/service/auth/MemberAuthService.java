package com.example.demo.service.auth;

import com.example.demo.dto.auth.LoginResponse;
import com.example.demo.dto.auth.TokenResponse;
import com.example.demo.entity.auth.RefreshToken;
import com.example.demo.entity.member.Member;
import com.example.demo.exception.auth.AuthErrorCode;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.security.TokenHasher;
import com.example.demo.global.security.jwt.JwtProvider;
import com.example.demo.repository.auth.RefreshTokenRepository;
import com.example.demo.repository.member.MemberRepository;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/**
 * 회원 조회/가입과 토큰 발급·저장을 하나의 트랜잭션으로 처리한다.
 * 외부 API(카카오 등) 호출은 트랜잭션 밖({@link AuthService})에서 끝낸 뒤 이 클래스를 호출한다.
 */
@Service
@RequiredArgsConstructor
public class MemberAuthService {

    private static final int NICKNAME_MAX_LENGTH = 30;
    private static final String DEFAULT_NICKNAME_PREFIX = "사용자";

    private final MemberRepository memberRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtProvider jwtProvider;

    /**
     * provider + providerId 로 회원을 조회하고, 없으면 가입시킨 뒤 서버 토큰을 발급한다.
     */
    @Transactional
    public LoginResponse loginOrSignUp(SocialProfile profile) {
        Optional<Member> existingMember =
                memberRepository.findByProviderAndProviderId(profile.provider(), profile.providerId());
        boolean isNewMember = existingMember.isEmpty();
        Member member = existingMember.orElseGet(() -> memberRepository.save(
                Member.create(profile.provider(), profile.providerId(), resolveNickname(profile.nickname()),
                        profile.profileImageUrl())
        ));

        return LoginResponse.of(issueTokens(member.getId()), isNewMember);
    }

    /**
     * Refresh Token 을 검증하고 Access/Refresh Token 을 모두 새로 발급한다 (Refresh Token Rotation).
     * 저장된 해시가 요청 토큰과 일치할 때만 교체하는 조건부 UPDATE 로 처리해, 같은 토큰의 동시 요청은 하나만 성공한다.
     */
    @Transactional
    public TokenResponse reissue(String refreshToken) {
        Long memberId = jwtProvider.getMemberIdFromRefreshToken(refreshToken)
                .orElseThrow(() -> new BusinessException(AuthErrorCode.INVALID_REFRESH_TOKEN));

        String newAccessToken = jwtProvider.createAccessToken(memberId);
        String newRefreshToken = jwtProvider.createRefreshToken(memberId);
        LocalDateTime now = LocalDateTime.now();

        int updated = refreshTokenRepository.rotateIfMatches(
                memberId,
                TokenHasher.sha256(refreshToken),
                TokenHasher.sha256(newRefreshToken),
                now.plus(jwtProvider.getRefreshTokenExpiration()),
                now
        );
        if (updated == 0) {
            throw new BusinessException(AuthErrorCode.INVALID_REFRESH_TOKEN);
        }

        return new TokenResponse(newAccessToken, newRefreshToken);
    }

    private TokenResponse issueTokens(Long memberId) {
        String accessToken = jwtProvider.createAccessToken(memberId);
        String refreshToken = jwtProvider.createRefreshToken(memberId);
        String refreshTokenHash = TokenHasher.sha256(refreshToken);
        LocalDateTime expiresAt = LocalDateTime.now().plus(jwtProvider.getRefreshTokenExpiration());

        refreshTokenRepository.findByMemberId(memberId)
                .ifPresentOrElse(
                        saved -> saved.rotate(refreshTokenHash, expiresAt),
                        () -> refreshTokenRepository.save(RefreshToken.create(memberId, refreshTokenHash, expiresAt))
                );

        return new TokenResponse(accessToken, refreshToken);
    }

    private String resolveNickname(String nickname) {
        if (!StringUtils.hasText(nickname)) {
            return DEFAULT_NICKNAME_PREFIX + ThreadLocalRandom.current().nextInt(1000, 10000);
        }
        String stripped = nickname.strip();
        // 이모지 등 surrogate pair 가 잘리지 않도록 UTF-16 단위가 아닌 코드포인트 기준으로 자른다
        if (stripped.codePointCount(0, stripped.length()) <= NICKNAME_MAX_LENGTH) {
            return stripped;
        }
        return stripped.substring(0, stripped.offsetByCodePoints(0, NICKNAME_MAX_LENGTH));
    }
}
