package com.example.demo.dto.community;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record CommunityCommentListResponse(
        @Schema(description = "댓글 수 (답글 포함, 삭제 · 신고로 숨겨진 댓글 제외, 상세의 commentCount 와 같음)", example = "5")
        long commentCount,
        @Schema(description = "최상위 댓글 (오래된 순), 답글은 replies 안에")
        List<CommunityCommentResponse> comments
) {
}
