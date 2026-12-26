package com.example.demo.dto.shouldibuy;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record ShouldIBuyHistoryResponse(
        @Schema(description = "내가 쓴 살까말까 (최신순, 그룹 · 커뮤니티 공개 모두)")
        List<ShouldIBuySummaryResponse> items,
        @Schema(description = "다음 페이지가 있는지", example = "true")
        boolean hasNext,
        @Schema(description = "다음 페이지 커서 (마지막 페이지면 null)", nullable = true)
        String nextCursor
) {
}
