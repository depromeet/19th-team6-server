package com.example.demo.global.websocket;

import com.example.demo.global.security.ActiveMemberChecker;
import com.example.demo.global.security.jwt.JwtAuthenticationFilter;
import com.example.demo.global.security.jwt.JwtProvider;
import com.example.demo.global.security.jwt.JwtProvider.AccessToken;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

/**
 * /ws 핸드셰이크 인증. Authorization: Bearer {accessToken} 헤더를 우선 보고,
 * 없으면 access_token 쿼리 파라미터를 본다 (브라우저 WebSocket API가 핸드셰이크에 커스텀 헤더를 못 넣어서
 * 수동 테스트용으로 열어둔 경로 — access 로그에 토큰이 남을 수 있다).
 * 실패하거나 탈퇴한 회원이면 401. 성공하면 회원 id 와 토큰 만료 시각을 세션 속성에 넣는다.
 */
@Component
@RequiredArgsConstructor
public class JwtHandshakeInterceptor implements HandshakeInterceptor {

    static final String MEMBER_ID = "memberId";
    static final String EXPIRES_AT = "expiresAt";
    private static final String QUERY_TOKEN_PARAM = "access_token";

    private final JwtProvider jwtProvider;
    private final ActiveMemberChecker activeMemberChecker;

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler wsHandler,
                                   Map<String, Object> attributes) {
        Optional<AccessToken> token = Optional.empty();
        if (request instanceof ServletServerHttpRequest servletRequest) {
            String rawToken = JwtAuthenticationFilter.resolveToken(servletRequest.getServletRequest());
            if (rawToken == null) {
                rawToken = servletRequest.getServletRequest().getParameter(QUERY_TOKEN_PARAM);
            }
            token = Optional.ofNullable(rawToken).flatMap(jwtProvider::parseAccessToken)
                    .filter(accessToken -> activeMemberChecker.isActive(accessToken.memberId()));
        }
        if (token.isEmpty()) {
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
        attributes.put(MEMBER_ID, token.get().memberId());
        attributes.put(EXPIRES_AT, token.get().expiresAt());
        return true;
    }

    @Override
    public void afterHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler wsHandler,
                               Exception exception) {
    }
}
