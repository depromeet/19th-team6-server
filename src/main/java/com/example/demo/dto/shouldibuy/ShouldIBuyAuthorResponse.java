package com.example.demo.dto.shouldibuy;

import com.example.demo.entity.member.Member;
import io.swagger.v3.oas.annotations.media.Schema;

public record ShouldIBuyAuthorResponse(
        @Schema(description = "회원 id", example = "7")
        Long memberId,
        @Schema(description = "닉네임. 커뮤니티에서 보는 사람에게는 커뮤니티 닉네임 (없으면 null → 앱에서 '익명')",
                example = "뭉치", nullable = true)
        String nickname,
        @Schema(description = "프로필 이미지", nullable = true)
        String profileImageUrl
) {

    public static ShouldIBuyAuthorResponse from(Member member) {
        return new ShouldIBuyAuthorResponse(member.getId(), member.displayNickname(), member.getProfileImageUrl());
    }

    /** 커뮤니티에서 보는 사람에게 보여 줄 작성자 (커뮤니티 닉네임) */
    public static ShouldIBuyAuthorResponse community(Member member) {
        return new ShouldIBuyAuthorResponse(member.getId(), member.displayCommunityNickname(),
                member.getProfileImageUrl());
    }
}
