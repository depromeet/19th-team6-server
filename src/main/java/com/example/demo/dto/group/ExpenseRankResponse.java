package com.example.demo.dto.group;

import io.swagger.v3.oas.annotations.media.Schema;

public record ExpenseRankResponse(
        @Schema(description = "순위 (동점은 같은 순위, 다음 순위는 건너뜀: 1, 1, 3)", example = "1")
        int rank,
        @Schema(description = "회원 id", example = "7")
        Long memberId,
        @Schema(description = "닉네임", example = "뭉치")
        String nickname,
        @Schema(description = "프로필 이미지", example = "https://cdn.example.com/profile.png", nullable = true)
        String profileImageUrl,
        @Schema(description = "나인지", example = "false")
        boolean isMe,
        @Schema(description = "어제 지출 합계", example = "48000")
        long expense
) {
}
