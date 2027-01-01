package com.example.demo.dto.shouldibuy;

import io.swagger.v3.oas.annotations.media.Schema;

/** 답글에 단 답글의 답한 사람 (화면에 "@닉네임") */
public record CommentMentionResponse(
        @Schema(description = "회원 id", example = "8")
        Long memberId,
        @Schema(description = "닉네임. 작성자 닉네임과 같은 규칙 (그룹 닉네임 / 커뮤니티 닉네임, 탈퇴했으면 \"탈퇴한 뭉치\", 커뮤니티 닉네임이 없으면 null → 앱에서 '익명')",
                example = "뭉치", nullable = true)
        String nickname
) {
}
