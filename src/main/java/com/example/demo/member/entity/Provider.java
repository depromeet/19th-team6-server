package com.example.demo.member.entity;

public enum Provider {
    KAKAO,
    APPLE,
    /** 프리런칭용 게스트 회원 (providerId = deviceId) */
    GUEST
}
