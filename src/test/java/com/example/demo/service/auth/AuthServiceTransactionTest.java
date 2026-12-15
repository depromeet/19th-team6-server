package com.example.demo.service.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.BDDMockito.willThrow;

import com.example.demo.client.kakao.KakaoApiClient;
import com.example.demo.client.kakao.KakaoUserResponse;
import com.example.demo.client.kakao.KakaoUserResponse.KakaoAccount;
import com.example.demo.client.kakao.KakaoUserResponse.Profile;
import com.example.demo.dto.auth.LoginResponse;
import com.example.demo.entity.auth.RefreshToken;
import com.example.demo.entity.member.Provider;
import com.example.demo.repository.auth.RefreshTokenRepository;
import com.example.demo.repository.member.MemberRepository;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 카카오 API 호출은 트랜잭션 밖, 회원 조회/가입 + refresh 토큰 저장은 하나의 트랜잭션인지 검증한다.
 */
@SpringBootTest
class AuthServiceTransactionTest {

    private static final String KAKAO_ACCESS_TOKEN = "kakao-access-token";
    private static final long KAKAO_ID = 987654321L;

    @Autowired
    private AuthService authService;

    @Autowired
    private MemberRepository memberRepository;

    @MockitoBean
    private KakaoApiClient kakaoApiClient;

    @MockitoSpyBean
    private RefreshTokenRepository refreshTokenRepository;

    @AfterEach
    void tearDown() {
        refreshTokenRepository.deleteAll();
        memberRepository.deleteAll();
    }

    @Test
    void 카카오_API는_트랜잭션_밖에서_호출되고_회원_가입과_토큰_저장은_트랜잭션_안에서_처리된다() {
        AtomicReference<Boolean> txActiveDuringKakaoCall = new AtomicReference<>();
        AtomicReference<Boolean> txActiveDuringTokenSave = new AtomicReference<>();

        given(kakaoApiClient.getUserInfo(KAKAO_ACCESS_TOKEN)).willAnswer(invocation -> {
            txActiveDuringKakaoCall.set(TransactionSynchronizationManager.isActualTransactionActive());
            return kakaoUser();
        });
        // Spring Data 리포지토리는 인터페이스 프록시라 callRealMethod 불가 → 트랜잭션 여부만 기록하고 인자를 그대로 반환
        willAnswer(invocation -> {
            txActiveDuringTokenSave.set(TransactionSynchronizationManager.isActualTransactionActive());
            return invocation.getArgument(0);
        }).given(refreshTokenRepository).save(any(RefreshToken.class));

        LoginResponse response = authService.kakaoLogin(KAKAO_ACCESS_TOKEN);

        assertThat(response.isNewMember()).isTrue();
        assertThat(txActiveDuringKakaoCall.get()).isFalse();
        assertThat(txActiveDuringTokenSave.get()).isTrue();
        assertThat(memberRepository.findByProviderAndProviderId(Provider.KAKAO, String.valueOf(KAKAO_ID)))
                .isPresent();
    }

    @Test
    void refresh_토큰_저장이_실패하면_회원_가입도_롤백된다() {
        given(kakaoApiClient.getUserInfo(KAKAO_ACCESS_TOKEN)).willReturn(kakaoUser());
        willThrow(new IllegalStateException("refresh token 저장 실패"))
                .given(refreshTokenRepository).save(any(RefreshToken.class));

        assertThatThrownBy(() -> authService.kakaoLogin(KAKAO_ACCESS_TOKEN))
                .isInstanceOf(IllegalStateException.class);

        assertThat(memberRepository.findByProviderAndProviderId(Provider.KAKAO, String.valueOf(KAKAO_ID)))
                .isEmpty();
    }

    private KakaoUserResponse kakaoUser() {
        return new KakaoUserResponse(KAKAO_ID, new KakaoAccount(new Profile("트랜잭션테스트", null)));
    }
}
