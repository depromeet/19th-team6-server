package com.example.demo.global.security;

/**
 * 토큰의 회원이 아직 탈퇴하지 않았는지. JWT 는 서명만으로 검증되므로 탈퇴 후에도 만료 전까지 유효해서,
 * HTTP 요청(JwtAuthenticationFilter)과 웹소켓 핸드셰이크에서 한 번 더 확인해 탈퇴한 회원은 401 로 막는다.
 */
@FunctionalInterface
public interface ActiveMemberChecker {

    /** 회원 확인 없이 통과 (DB 가 없는 @WebMvcTest 슬라이스용) */
    ActiveMemberChecker ALLOW_ALL = memberId -> true;

    boolean isActive(Long memberId);
}
