package com.example.demo.member.dto;

public record GuestTokenResponse(
        Long memberId,
        String accessToken,
        boolean isNewMember
) {
}
