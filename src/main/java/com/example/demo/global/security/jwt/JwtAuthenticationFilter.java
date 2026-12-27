package com.example.demo.global.security.jwt;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import com.example.demo.global.security.ActiveMemberChecker;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authorization: Bearer {token} 을 파싱해 SecurityContext 에 memberId 를 저장한다.
 * 토큰이 없거나 유효하지 않거나 탈퇴한 회원이면 인증 없이 다음 필터로 넘기고, 401 판단은 AuthenticationEntryPoint 에 맡긴다.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtProvider jwtProvider;
    private final ActiveMemberChecker activeMemberChecker;

    public JwtAuthenticationFilter(JwtProvider jwtProvider, ActiveMemberChecker activeMemberChecker) {
        this.jwtProvider = jwtProvider;
        this.activeMemberChecker = activeMemberChecker;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String token = resolveToken(request);

        if (token != null) {
            jwtProvider.getMemberIdFromAccessToken(token).filter(activeMemberChecker::isActive).ifPresent(memberId -> {
                UsernamePasswordAuthenticationToken authentication =
                        UsernamePasswordAuthenticationToken.authenticated(memberId, null, List.of());
                SecurityContext context = SecurityContextHolder.createEmptyContext();
                context.setAuthentication(authentication);
                SecurityContextHolder.setContext(context);
            });
        }

        filterChain.doFilter(request, response);
    }

    /** Authorization: Bearer 헤더의 토큰 (웹소켓 핸드셰이크도 같은 규칙으로 읽는다). 없으면 null */
    public static String resolveToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        // HTTP 인증 스킴은 대소문자를 구분하지 않으므로 접두사만 대소문자 무시 비교 (토큰 원문은 그대로)
        if (StringUtils.hasText(header) && header.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
            String token = header.substring(BEARER_PREFIX.length()).trim();
            return StringUtils.hasText(token) ? token : null;
        }
        return null;
    }
}
