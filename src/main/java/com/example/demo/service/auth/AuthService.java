package com.example.demo.service.auth;

import com.example.demo.client.apple.AppleTokenVerifier;
import com.example.demo.client.kakao.KakaoApiClient;
import com.example.demo.client.kakao.KakaoUserResponse;
import com.example.demo.dto.auth.LoginResponse;
import com.example.demo.dto.auth.TokenResponse;
import com.example.demo.entity.member.Provider;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 인증 API 진입점.
 * 외부 API 호출 동안 DB 커넥션을 잡지 않도록 이 클래스에는 트랜잭션을 걸지 않고,
 * DB 작업은 별도 빈인 {@link MemberAuthService} 의 @Transactional 메서드로 위임한다.
 * (같은 클래스 내부 호출은 프록시를 거치지 않아 @Transactional 이 적용되지 않으므로 클래스를 분리)
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final KakaoApiClient kakaoApiClient;
    private final AppleTokenVerifier appleTokenVerifier;
    private final MemberAuthService memberAuthService;

    /**
     * 카카오 accessToken 으로 카카오 회원을 확인(트랜잭션 밖)한 뒤, 회원 조회/가입 + 토큰 발급(트랜잭션)을 수행한다.
     */
    public LoginResponse kakaoLogin(String kakaoAccessToken) {
        KakaoUserResponse kakaoUser = kakaoApiClient.getUserInfo(kakaoAccessToken);

        return memberAuthService.loginOrSignUp(new SocialProfile(
                Provider.KAKAO,
                String.valueOf(kakaoUser.id()),
                kakaoUser.nickname(),
                kakaoUser.profileImageUrl()
        ));
    }

    /**
     * 애플 identityToken 을 검증(트랜잭션 밖)한 뒤 sub 로 회원 조회/가입 + 토큰 발급(트랜잭션)을 수행한다.
     * 애플은 닉네임/프로필 사진을 주지 않으므로 기본 닉네임 규칙을 따른다.
     */
    public LoginResponse appleLogin(String identityToken) {
        String appleUserId = appleTokenVerifier.verify(identityToken);

        return memberAuthService.loginOrSignUp(new SocialProfile(Provider.APPLE, appleUserId, null, null));
    }

    public TokenResponse reissue(String refreshToken) {
        return memberAuthService.reissue(refreshToken);
    }
}
