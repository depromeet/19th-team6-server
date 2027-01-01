package com.example.demo.dto.shouldibuy;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record CommentListResponse(
        @Schema(description = "댓글 수 (답글 포함, 삭제 · 탈퇴한 회원의 자리표시 제외, 가려진 댓글 포함)", example = "5")
        long commentCount,
        @Schema(description = "최상위 댓글 (오래된 순), 답글은 replies 안에")
        List<CommentResponse> comments
) {
}
