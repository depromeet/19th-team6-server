package com.example.demo.client.kakao;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.demo.exception.auth.AuthErrorCode;
import com.example.demo.global.exception.BusinessException;
import java.time.Duration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class KakaoApiClientTest {

    // 요청이 나가면 연결 실패(KAKAO_API_ERROR)가 나므로, INVALID_KAKAO_TOKEN 이면 헤더 생성 전에 거부된 것
    private final KakaoApiClient kakaoApiClient = new KakaoApiClient(
            new KakaoProperties("http://127.0.0.1:1/v2/user/me", Duration.ofMillis(200), Duration.ofMillis(200)));

    @ParameterizedTest
    @ValueSource(strings = {"valid-token\n", "valid-token\r\n", "valid\rtoken", "valid\u0000token"})
    void 토큰에_CR_LF_등_제어_문자가_있으면_헤더를_만들기_전에_토큰_원문_없이_거부한다(String token) {
        assertThatThrownBy(() -> kakaoApiClient.getUserInfo(token))
                .isInstanceOf(BusinessException.class)
                .hasMessageNotContaining("valid")
                .extracting("errorCode").isEqualTo(AuthErrorCode.INVALID_KAKAO_TOKEN);
    }
}
