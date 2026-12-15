package com.example.demo.service.auth;

import com.example.demo.entity.member.Provider;

/**
 * 소셜 provider 에서 확인한 회원 정보 (외부 API 응답 → 서비스 계층 전달용).
 */
public record SocialProfile(
        Provider provider,
        String providerId,
        String nickname,
        String profileImageUrl
) {
}
