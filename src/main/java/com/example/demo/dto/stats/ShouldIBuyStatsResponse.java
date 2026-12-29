package com.example.demo.dto.stats;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;

public record ShouldIBuyStatsResponse(
        @Schema(type = "string", example = "2026-12")
        YearMonth yearMonth,
        @Schema(description = "참은 글들의 아낀 금액 합 (살까 말까는 상품 가격, 뭐 살까는 가장 싼 상품 가격)", example = "359000")
        long savedAmount,
        @Schema(description = "아낀 금액 ÷ 그 달 하루 목표 (버림). 목표가 없으면 null", example = "22", nullable = true)
        Long savedDays,
        @Schema(description = "참은 횟수", example = "3")
        long notBoughtCount,
        @Schema(description = "산 횟수", example = "1")
        long boughtCount,
        @Schema(description = "참은 것 (아낀 금액 큰 순)")
        List<Item> items
) {

    public record Item(
            @Schema(example = "1")
            Long shouldIBuyId,
            @Schema(example = "에어팟 살까 말까")
            String title,
            @Schema(description = "아낀 금액 기준 상품의 이름 (없으면 null)", nullable = true)
            String productName,
            @Schema(description = "아낀 금액 기준 상품의 첫 사진 (없으면 null)", nullable = true)
            String thumbnailUrl,
            @Schema(example = "359000")
            long savedAmount,
            @Schema(description = "결정 시각 (한국 시간)")
            LocalDateTime decidedAt
    ) {
    }
}
