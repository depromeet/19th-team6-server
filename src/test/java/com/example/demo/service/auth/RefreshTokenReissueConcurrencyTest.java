package com.example.demo.service.auth;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.client.kakao.KakaoApiClient;
import com.example.demo.dto.auth.TokenResponse;
import com.example.demo.entity.auth.RefreshToken;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.security.TokenHasher;
import com.example.demo.global.security.jwt.JwtProvider;
import com.example.demo.repository.auth.RefreshTokenRepository;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * 같은 refresh 토큰으로 동시에 재발급을 요청하면 하나만 성공하는지 실제 DB(H2)로 검증한다.
 */
@SpringBootTest
class RefreshTokenReissueConcurrencyTest {

    private static final long MEMBER_ID = 777L;
    private static final int THREAD_COUNT = 10;

    @Autowired
    private AuthService authService;

    @Autowired
    private JwtProvider jwtProvider;

    @Autowired
    private RefreshTokenRepository refreshTokenRepository;

    @MockitoBean
    private KakaoApiClient kakaoApiClient;

    @AfterEach
    void tearDown() {
        refreshTokenRepository.deleteAll();
    }

    @Test
    void 같은_refresh_토큰으로_동시에_재발급하면_하나만_성공한다() throws Exception {
        String refreshToken = jwtProvider.createRefreshToken(MEMBER_ID);
        refreshTokenRepository.save(RefreshToken.create(
                MEMBER_ID, TokenHasher.sha256(refreshToken), LocalDateTime.now().plusDays(14)));

        ExecutorService executor = Executors.newFixedThreadPool(THREAD_COUNT);
        CountDownLatch ready = new CountDownLatch(THREAD_COUNT);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<TokenResponse>> futures = new ArrayList<>();
        Callable<TokenResponse> task = () -> {
            ready.countDown();
            start.await();
            try {
                return authService.reissue(refreshToken);
            } catch (BusinessException e) {
                return null;
            }
        };
        for (int i = 0; i < THREAD_COUNT; i++) {
            futures.add(executor.submit(task));
        }
        ready.await();
        start.countDown();

        List<TokenResponse> successes = new ArrayList<>();
        for (Future<TokenResponse> future : futures) {
            TokenResponse response = future.get();
            if (response != null) {
                successes.add(response);
            }
        }
        executor.shutdown();

        assertThat(successes).hasSize(1);
        RefreshToken saved = refreshTokenRepository.findByMemberId(MEMBER_ID).orElseThrow();
        assertThat(saved.getTokenHash()).isEqualTo(TokenHasher.sha256(successes.get(0).refreshToken()));
    }
}
