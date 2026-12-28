package com.example.demo.dto.shouldibuy;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record ShouldIBuyListResponse(
        @Schema(description = "그룹 탭(내 그룹들에 올라온 남의 글 중 투표 중) 개수", example = "3")
        long groupCount,
        @Schema(description = "내 글 탭(내 글 중 투표 중) 개수", example = "1")
        long mineCount,
        @Schema(description = "그룹 탭 글 (최신순)")
        List<ShouldIBuySummaryResponse> groupItems,
        @Schema(description = "내 글 탭 글 (최신순)")
        List<ShouldIBuySummaryResponse> mineItems
) {
}
