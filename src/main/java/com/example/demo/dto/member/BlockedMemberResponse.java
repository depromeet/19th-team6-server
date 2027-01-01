package com.example.demo.dto.member;

import com.example.demo.entity.member.MemberBlock;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

public record BlockedMemberResponse(
        @Schema(description = "차단한 회원 id", example = "7")
        Long memberId,
        @Schema(description = "커뮤니티 닉네임 (설정 전이면 null)", example = "절약왕뭉치", nullable = true)
        String communityNickname,
        @Schema(description = "프로필 이미지", nullable = true)
        String profileImageUrl,
        @Schema(description = "차단한 시각 (한국 시간)")
        LocalDateTime blockedAt
) {

    public static BlockedMemberResponse from(MemberBlock block) {
        return new BlockedMemberResponse(block.getBlocked().getId(), block.getBlocked().displayCommunityNickname(),
                block.getBlocked().getProfileImageUrl(), block.getCreatedAt());
    }
}
