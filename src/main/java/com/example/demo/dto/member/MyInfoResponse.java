package com.example.demo.dto.member;

import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.Provider;
import io.swagger.v3.oas.annotations.media.Schema;

public record MyInfoResponse(
        @Schema(description = "회원 id", example = "1")
        Long memberId,
        @Schema(description = "닉네임", example = "뭉치")
        String nickname,
        @Schema(description = "프로필 사진 URL (null 이면 기본 이미지)", nullable = true)
        String profileImageUrl,
        @Schema(description = "커뮤니티 닉네임 (설정 전이면 null)", nullable = true, example = "절약왕뭉치")
        String communityNickname,
        @Schema(description = "로그인 수단: KAKAO / APPLE", example = "KAKAO")
        Provider provider,
        @Schema(description = "온보딩(약관 동의 + 닉네임 설정)을 끝냈는지", example = "true")
        boolean onboardingCompleted,
        @Schema(description = "마케팅 정보 수신 동의 여부 (온보딩 전이면 false)", example = "false")
        boolean marketingAgreed
) {

    public static MyInfoResponse of(Member member, boolean marketingAgreed) {
        return new MyInfoResponse(member.getId(), member.getNickname(), member.getProfileImageUrl(),
                member.getCommunityNickname(), member.getProvider(), member.isOnboardingCompleted(), marketingAgreed);
    }
}
