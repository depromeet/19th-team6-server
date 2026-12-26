package com.example.demo.dto.community;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record CommunityFeedResponse(
        @Schema(description = "피드 항목 (최신순)")
        List<CommunityFeedItemResponse> items,
        @Schema(description = "다음 페이지가 있는지", example = "true")
        boolean hasNext,
        @Schema(description = "다음 페이지 커서 (마지막 페이지면 null)", nullable = true)
        String nextCursor
) {
}
