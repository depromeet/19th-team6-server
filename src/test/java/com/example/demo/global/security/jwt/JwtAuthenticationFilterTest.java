package com.example.demo.global.security.jwt;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.global.security.ActiveMemberChecker;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

class JwtAuthenticationFilterTest {

    private static final long MEMBER_ID = 1L;

    private final JwtProvider jwtProvider = new JwtProvider(new JwtProperties(
            "test-only-dummy-jwt-secret-not-for-production-0123456789",
            Duration.ofHours(1), Duration.ofDays(14)));
    private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwtProvider, ActiveMemberChecker.ALLOW_ALL);

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Bearer ", "bearer ", "BEARER ", "bEaReR "})
    void Bearer_접두사는_대소문자를_구분하지_않는다(String prefix) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, prefix + jwtProvider.createAccessToken(MEMBER_ID));

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertThat(authentication).isNotNull();
        assertThat(authentication.getPrincipal()).isEqualTo(MEMBER_ID);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Basic ", "Bearer", "Token "})
    void Bearer_스킴이_아니면_인증하지_않는다(String prefix) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, prefix + jwtProvider.createAccessToken(MEMBER_ID));

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void 탈퇴한_회원의_토큰이면_인증하지_않는다() throws Exception {
        JwtAuthenticationFilter withdrawnFilter = new JwtAuthenticationFilter(jwtProvider, memberId -> false);
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + jwtProvider.createAccessToken(MEMBER_ID));

        withdrawnFilter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }
}
