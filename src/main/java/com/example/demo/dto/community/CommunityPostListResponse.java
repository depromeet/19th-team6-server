package com.example.demo.dto.community;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record CommunityPostListResponse(
        @Schema(description = "글 (최신순, 북마크 목록은 북마크한 순)")
        List<CommunityPostSummaryResponse> items,
        @Schema(description = "다음 페이지가 있는지", example = "true")
        boolean hasNext,
        @Schema(description = "다음 페이지 커서 (마지막 페이지면 null)", nullable = true)
        String nextCursor
) {
}
