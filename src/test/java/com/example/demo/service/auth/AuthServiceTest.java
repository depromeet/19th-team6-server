package com.example.demo.service.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.example.demo.client.apple.AppleTokenVerifier;
import com.example.demo.client.kakao.KakaoApiClient;
import com.example.demo.client.kakao.KakaoUserResponse;
import com.example.demo.client.kakao.KakaoUserResponse.KakaoAccount;
import com.example.demo.client.kakao.KakaoUserResponse.Profile;
import com.example.demo.dto.auth.LoginResponse;
import com.example.demo.dto.auth.TokenResponse;
import com.example.demo.entity.auth.RefreshToken;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.Provider;
import com.example.demo.exception.auth.AuthErrorCode;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.security.TokenHasher;
import com.example.demo.global.security.jwt.JwtProperties;
import com.example.demo.global.security.jwt.JwtProvider;
import com.example.demo.repository.auth.RefreshTokenRepository;
import com.example.demo.repository.member.MemberRepository;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String KAKAO_ACCESS_TOKEN = "kakao-access-token";
    private static final long KAKAO_ID = 123456789L;
    private static final long MEMBER_ID = 1L;

    @Mock
    private KakaoApiClient kakaoApiClient;

    @Mock
    private AppleTokenVerifier appleTokenVerifier;

    @Mock
    private MemberRepository memberRepository;

    @Mock
    private RefreshTokenRepository refreshTokenRepository;

    private JwtProvider jwtProvider;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        jwtProvider = new JwtProvider(new JwtProperties(
                "test-only-dummy-jwt-secret-not-for-production-0123456789",
                Duration.ofHours(1), Duration.ofDays(14)));
        authService = new AuthService(kakaoApiClient, appleTokenVerifier,
                new MemberAuthService(memberRepository, refreshTokenRepository, jwtProvider));
    }

    @Nested
    class 카카오_로그인 {

        @Test
        void 온보딩을_끝낸_기존_회원이면_토큰을_발급하고_isNewMember는_false다() {
            given(kakaoApiClient.getUserInfo(KAKAO_ACCESS_TOKEN)).willReturn(kakaoUser("카카오닉네임"));
            given(memberRepository.findByProviderAndProviderId(Provider.KAKAO, String.valueOf(KAKAO_ID)))
                    .willReturn(Optional.of(onboardedMember()));
            given(refreshTokenRepository.findByMemberId(MEMBER_ID)).willReturn(Optional.empty());

            LoginResponse response = authService.kakaoLogin(KAKAO_ACCESS_TOKEN);

            assertThat(response.isNewMember()).isFalse();
            assertThat(jwtProvider.getMemberIdFromAccessToken(response.accessToken())).contains(MEMBER_ID);
            assertThat(jwtProvider.getMemberIdFromRefreshToken(response.refreshToken())).contains(MEMBER_ID);
            verify(memberRepository, never()).save(any());

            ArgumentCaptor<RefreshToken> captor = ArgumentCaptor.forClass(RefreshToken.class);
            verify(refreshTokenRepository).save(captor.capture());
            assertThat(captor.getValue().getMemberId()).isEqualTo(MEMBER_ID);
            assertThat(captor.getValue().getTokenHash()).isEqualTo(TokenHasher.sha256(response.refreshToken()));
            assertThat(captor.getValue().getTokenHash()).isNotEqualTo(response.refreshToken());
        }

        @Test
        void 가입했지만_온보딩을_끝내지_않은_회원이면_isNewMember는_true다() {
            given(kakaoApiClient.getUserInfo(KAKAO_ACCESS_TOKEN)).willReturn(kakaoUser("카카오닉네임"));
            given(memberRepository.findByProviderAndProviderId(Provider.KAKAO, String.valueOf(KAKAO_ID)))
                    .willReturn(Optional.of(member()));
            given(refreshTokenRepository.findByMemberId(MEMBER_ID)).willReturn(Optional.empty());

            LoginResponse response = authService.kakaoLogin(KAKAO_ACCESS_TOKEN);

            assertThat(response.isNewMember()).isTrue();
            assertThat(jwtProvider.getMemberIdFromAccessToken(response.accessToken())).contains(MEMBER_ID);
            verify(memberRepository, never()).save(any());
        }

        @Test
        void 신규_회원이면_카카오_프로필로_가입시키고_isNewMember는_true다() {
            given(kakaoApiClient.getUserInfo(KAKAO_ACCESS_TOKEN)).willReturn(kakaoUser("카카오닉네임"));
            given(memberRepository.findByProviderAndProviderId(Provider.KAKAO, String.valueOf(KAKAO_ID)))
                    .willReturn(Optional.empty());
            given(memberRepository.save(any(Member.class))).willAnswer(invocation -> {
                Member saved = invocation.getArgument(0);
                ReflectionTestUtils.setField(saved, "id", MEMBER_ID);
                return saved;
            });
            given(refreshTokenRepository.findByMemberId(MEMBER_ID)).willReturn(Optional.empty());

            LoginResponse response = authService.kakaoLogin(KAKAO_ACCESS_TOKEN);

            assertThat(response.isNewMember()).isTrue();
            assertThat(jwtProvider.getMemberIdFromAccessToken(response.accessToken())).contains(MEMBER_ID);

            ArgumentCaptor<Member> captor = ArgumentCaptor.forClass(Member.class);
            verify(memberRepository).save(captor.capture());
            Member created = captor.getValue();
            assertThat(created.getProvider()).isEqualTo(Provider.KAKAO);
            assertThat(created.getProviderId()).isEqualTo(String.valueOf(KAKAO_ID));
            assertThat(created.getNickname()).isEqualTo("카카오닉네임");
            assertThat(created.getProfileImageUrl()).isEqualTo("https://example.com/profile.png");
        }

        @Test
        void 카카오_닉네임이_없으면_기본_닉네임으로_가입한다() {
            given(kakaoApiClient.getUserInfo(KAKAO_ACCESS_TOKEN))
                    .willReturn(new KakaoUserResponse(KAKAO_ID, null));
            given(memberRepository.findByProviderAndProviderId(Provider.KAKAO, String.valueOf(KAKAO_ID)))
                    .willReturn(Optional.empty());
            given(memberRepository.save(any(Member.class))).willAnswer(invocation -> {
                Member saved = invocation.getArgument(0);
                ReflectionTestUtils.setField(saved, "id", MEMBER_ID);
                return saved;
            });
            given(refreshTokenRepository.findByMemberId(MEMBER_ID)).willReturn(Optional.empty());

            authService.kakaoLogin(KAKAO_ACCESS_TOKEN);

            ArgumentCaptor<Member> captor = ArgumentCaptor.forClass(Member.class);
            verify(memberRepository).save(captor.capture());
            assertThat(captor.getValue().getNickname()).matches("사용자\\d{4}");
            assertThat(captor.getValue().getProfileImageUrl()).isNull();
        }

        @Test
        void 이미_저장된_refresh_토큰이_있으면_새_토큰으로_교체한다() {
            RefreshToken saved = RefreshToken.create(MEMBER_ID, "old-refresh-token", LocalDateTime.now());
            given(kakaoApiClient.getUserInfo(KAKAO_ACCESS_TOKEN)).willReturn(kakaoUser("카카오닉네임"));
            given(memberRepository.findByProviderAndProviderId(Provider.KAKAO, String.valueOf(KAKAO_ID)))
                    .willReturn(Optional.of(member()));
            given(refreshTokenRepository.findByMemberId(MEMBER_ID)).willReturn(Optional.of(saved));

            LoginResponse response = authService.kakaoLogin(KAKAO_ACCESS_TOKEN);

            assertThat(saved.getTokenHash()).isEqualTo(TokenHasher.sha256(response.refreshToken()));
            assertThat(saved.getExpiresAt()).isAfter(LocalDateTime.now().plusDays(13));
            verify(refreshTokenRepository, never()).save(any());
        }

        @Test
        void 닉네임이_30자를_넘으면_코드포인트_기준으로_잘라_이모지를_깨뜨리지_않는다() {
            String nickname = "가".repeat(29) + "😀" + "나다";
            given(kakaoApiClient.getUserInfo(KAKAO_ACCESS_TOKEN)).willReturn(kakaoUser(nickname));
            given(memberRepository.findByProviderAndProviderId(Provider.KAKAO, String.valueOf(KAKAO_ID)))
                    .willReturn(Optional.empty());
            given(memberRepository.save(any(Member.class))).willAnswer(invocation -> {
                Member saved = invocation.getArgument(0);
                ReflectionTestUtils.setField(saved, "id", MEMBER_ID);
                return saved;
            });
            given(refreshTokenRepository.findByMemberId(MEMBER_ID)).willReturn(Optional.empty());

            authService.kakaoLogin(KAKAO_ACCESS_TOKEN);

            ArgumentCaptor<Member> captor = ArgumentCaptor.forClass(Member.class);
            verify(memberRepository).save(captor.capture());
            assertThat(captor.getValue().getNickname()).isEqualTo("가".repeat(29) + "😀");
        }

        @Test
        void 카카오_토큰이_유효하지_않으면_예외가_발생하고_회원을_조회하지_않는다() {
            given(kakaoApiClient.getUserInfo(KAKAO_ACCESS_TOKEN))
                    .willThrow(new BusinessException(AuthErrorCode.INVALID_KAKAO_TOKEN));

            assertThatThrownBy(() -> authService.kakaoLogin(KAKAO_ACCESS_TOKEN))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(AuthErrorCode.INVALID_KAKAO_TOKEN);
            verify(memberRepository, never()).findByProviderAndProviderId(any(), any());
        }
    }

    @Nested
    class 애플_로그인 {

        private static final String IDENTITY_TOKEN = "apple.identity.token";
        private static final String APPLE_SUB = "001234.abcdef.0123";

        @Test
        void 신규_회원이면_sub를_providerId로_기본_닉네임으로_가입시킨다() {
            given(appleTokenVerifier.verify(IDENTITY_TOKEN)).willReturn(APPLE_SUB);
            given(memberRepository.findByProviderAndProviderId(Provider.APPLE, APPLE_SUB))
                    .willReturn(Optional.empty());
            given(memberRepository.save(any(Member.class))).willAnswer(invocation -> {
                Member saved = invocation.getArgument(0);
                ReflectionTestUtils.setField(saved, "id", MEMBER_ID);
                return saved;
            });
            given(refreshTokenRepository.findByMemberId(MEMBER_ID)).willReturn(Optional.empty());

            LoginResponse response = authService.appleLogin(IDENTITY_TOKEN);

            assertThat(response.isNewMember()).isTrue();
            assertThat(jwtProvider.getMemberIdFromAccessToken(response.accessToken())).contains(MEMBER_ID);
            ArgumentCaptor<Member> captor = ArgumentCaptor.forClass(Member.class);
            verify(memberRepository).save(captor.capture());
            assertThat(captor.getValue().getProvider()).isEqualTo(Provider.APPLE);
            assertThat(captor.getValue().getProviderId()).isEqualTo(APPLE_SUB);
            assertThat(captor.getValue().getNickname()).matches("사용자\\d{4}");
            assertThat(captor.getValue().getProfileImageUrl()).isNull();
        }

        @Test
        void 애플_토큰이_유효하지_않으면_예외가_발생하고_회원을_조회하지_않는다() {
            given(appleTokenVerifier.verify(IDENTITY_TOKEN))
                    .willThrow(new BusinessException(AuthErrorCode.INVALID_APPLE_TOKEN));

            assertThatThrownBy(() -> authService.appleLogin(IDENTITY_TOKEN))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(AuthErrorCode.INVALID_APPLE_TOKEN);
            verify(memberRepository, never()).findByProviderAndProviderId(any(), any());
        }
    }

    @Nested
    class 토큰_재발급 {

        @Test
        void 저장된_refresh_토큰_해시와_일치하면_access와_refresh를_모두_새로_발급하고_새_해시로_교체한다() {
            String oldRefreshToken = jwtProvider.createRefreshToken(MEMBER_ID);
            given(refreshTokenRepository.rotateIfMatches(eq(MEMBER_ID), eq(TokenHasher.sha256(oldRefreshToken)),
                    anyString(), any(LocalDateTime.class), any(LocalDateTime.class))).willReturn(1);

            TokenResponse response = authService.reissue(oldRefreshToken);

            assertThat(jwtProvider.getMemberIdFromAccessToken(response.accessToken())).contains(MEMBER_ID);
            assertThat(response.refreshToken()).isNotEqualTo(oldRefreshToken);
            ArgumentCaptor<String> newHashCaptor = ArgumentCaptor.forClass(String.class);
            ArgumentCaptor<LocalDateTime> expiresAtCaptor = ArgumentCaptor.forClass(LocalDateTime.class);
            verify(refreshTokenRepository).rotateIfMatches(eq(MEMBER_ID), eq(TokenHasher.sha256(oldRefreshToken)),
                    newHashCaptor.capture(), expiresAtCaptor.capture(), any(LocalDateTime.class));
            assertThat(newHashCaptor.getValue()).isEqualTo(TokenHasher.sha256(response.refreshToken()));
            assertThat(expiresAtCaptor.getValue()).isAfter(LocalDateTime.now().plusDays(13));
        }

        @Test
        void 저장된_해시와_일치하지_않으면_예외가_발생한다_이미_교체되었거나_저장된_토큰이_없는_경우() {
            String refreshToken = jwtProvider.createRefreshToken(MEMBER_ID);
            given(refreshTokenRepository.rotateIfMatches(eq(MEMBER_ID), eq(TokenHasher.sha256(refreshToken)),
                    anyString(), any(LocalDateTime.class), any(LocalDateTime.class))).willReturn(0);

            assertInvalidRefreshToken(refreshToken);
        }

        @Test
        void access_토큰으로는_재발급할_수_없다() {
            assertInvalidRefreshToken(jwtProvider.createAccessToken(MEMBER_ID));
            verifyNoRotation();
        }

        @Test
        void 위조되거나_형식이_잘못된_토큰이면_예외가_발생한다() {
            assertInvalidRefreshToken("invalid.refresh.token");
            verifyNoRotation();
        }

        @Test
        void 만료된_refresh_토큰이면_예외가_발생한다() {
            JwtProvider expiredProvider = new JwtProvider(new JwtProperties(
                    "test-only-dummy-jwt-secret-not-for-production-0123456789",
                    Duration.ofHours(1), Duration.ofSeconds(-1)));

            assertInvalidRefreshToken(expiredProvider.createRefreshToken(MEMBER_ID));
            verifyNoRotation();
        }

        private void verifyNoRotation() {
            verify(refreshTokenRepository, never()).rotateIfMatches(anyLong(), any(), any(), any(), any());
        }

        private void assertInvalidRefreshToken(String refreshToken) {
            assertThatThrownBy(() -> authService.reissue(refreshToken))
                    .isInstanceOf(BusinessException.class)
                    .extracting("errorCode").isEqualTo(AuthErrorCode.INVALID_REFRESH_TOKEN);
        }
    }

    private KakaoUserResponse kakaoUser(String nickname) {
        return new KakaoUserResponse(KAKAO_ID,
                new KakaoAccount(new Profile(nickname, "https://example.com/profile.png")));
    }

    private Member onboardedMember() {
        Member member = member();
        member.completeOnboarding("기존회원", LocalDateTime.now());
        return member;
    }

    private Member member() {
        Member member = Member.create(Provider.KAKAO, String.valueOf(KAKAO_ID), "기존회원", null);
        ReflectionTestUtils.setField(member, "id", MEMBER_ID);
        return member;
    }
}
