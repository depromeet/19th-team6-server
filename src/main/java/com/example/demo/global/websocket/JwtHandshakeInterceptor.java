package com.example.demo.global.websocket;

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
 * /ws 핸드셰이크 인증. Authorization: Bearer {accessToken} 헤더만 본다 (쿼리 파라미터 토큰은 받지 않는다).
 * 실패하면 401. 성공하면 회원 id 와 토큰 만료 시각을 세션 속성에 넣는다.
 */
@Component
@RequiredArgsConstructor
public class JwtHandshakeInterceptor implements HandshakeInterceptor {

    static final String MEMBER_ID = "memberId";
    static final String EXPIRES_AT = "expiresAt";

    private final JwtProvider jwtProvider;

    @Override
    public boolean beforeHandshake(ServerHttpRequest request, ServerHttpResponse response, WebSocketHandler wsHandler,
                                   Map<String, Object> attributes) {
        Optional<AccessToken> token = Optional.empty();
        if (request instanceof ServletServerHttpRequest servletRequest) {
            token = Optional.ofNullable(JwtAuthenticationFilter.resolveToken(servletRequest.getServletRequest()))
                    .flatMap(jwtProvider::parseAccessToken);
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
