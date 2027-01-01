package com.example.demo.dto.community;

import io.swagger.v3.oas.annotations.media.Schema;

/** 답글에 단 답글의 답한 사람 (화면에 "@닉네임") */
public record CommunityCommentMentionResponse(
        @Schema(description = "회원 id", example = "8")
        Long memberId,
        @Schema(description = "커뮤니티 닉네임 (탈퇴했으면 \"탈퇴한 뭉치\")", example = "절약왕뭉치", nullable = true)
        String nickname
) {
}
