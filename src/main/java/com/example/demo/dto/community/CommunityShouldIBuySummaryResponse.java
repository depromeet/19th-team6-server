package com.example.demo.dto.community;

import com.example.demo.dto.shouldibuy.ShouldIBuyState;
import com.example.demo.entity.shouldibuy.ShouldIBuyType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

public record CommunityShouldIBuySummaryResponse(
        @Schema(description = "살까말까 id", example = "1")
        Long id,
        @Schema(description = "유형: BUY_OR_NOT(살까 말까) / CHOICE(뭐 살까)", example = "BUY_OR_NOT")
        ShouldIBuyType type,
        @Schema(description = "제목", example = "에어팟 살까 말까")
        String title,
        @Schema(description = "OPEN(투표 중) / DECIDING(마감, 결정 전) / DECIDED(결정함)", example = "OPEN")
        ShouldIBuyState status,
        @Schema(description = "첫 상품 사진 (없으면 null)", nullable = true)
        String thumbnailUrl,
        @Schema(description = "댓글 수 (답글 포함)", example = "4")
        long commentCount,
        @Schema(description = "작성 시각 (한국 시간)")
        LocalDateTime createdAt
) {
}
