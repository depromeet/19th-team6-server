package com.example.demo.global.config;

import com.example.demo.global.security.ActiveMemberChecker;
import com.example.demo.global.security.jwt.JwtAuthenticationEntryPoint;
import com.example.demo.global.security.jwt.JwtAuthenticationFilter;
import com.example.demo.global.security.jwt.JwtProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private static final String[] PERMIT_ALL_PATHS = {
            "/swagger-ui/**",
            "/v3/api-docs/**",
            "/api/v1/health",
            "/api/v1/auth/**",
            "/api/v1/terms/**",
            "/error",
            "/",
            "/ws",
            "/ws-test.html",
    };

    private final JwtProvider jwtProvider;
    private final JwtAuthenticationEntryPoint jwtAuthenticationEntryPoint;
    /** 운영에서는 항상 MemberActiveChecker. DB 가 없는 @WebMvcTest 슬라이스에서만 비어 있어 회원 확인 없이 통과한다. */
    private final ObjectProvider<ActiveMemberChecker> activeMemberChecker;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(PERMIT_ALL_PATHS).permitAll()
                        .anyRequest().authenticated()
                )
                .exceptionHandling(exception -> exception.authenticationEntryPoint(jwtAuthenticationEntryPoint))
                // @Component 로 등록하면 서블릿 필터로도 중복 등록되므로 Security 체인에만 직접 추가
                .addFilterBefore(new JwtAuthenticationFilter(jwtProvider,
                        activeMemberChecker.getIfAvailable(() -> ActiveMemberChecker.ALLOW_ALL)), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
