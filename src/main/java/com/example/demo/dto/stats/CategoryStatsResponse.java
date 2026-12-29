package com.example.demo.dto.stats;

import com.example.demo.dto.transaction.TransactionResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.YearMonth;
import java.util.List;

public record CategoryStatsResponse(
        @Schema(type = "string", example = "2026-12")
        YearMonth yearMonth,
        @Schema(example = "1")
        Long categoryId,
        @Schema(example = "식비")
        String name,
        @Schema(example = "food", nullable = true)
        String iconKey,
        @Schema(description = "그 달 이 카테고리 금액", example = "120000")
        long amount,
        @Schema(description = "그 달 전체 지출 대비 비율 (정수 %, 버림)", example = "35")
        int ratio,
        @Schema(description = "지난달 같은 기간 금액 - 이번 달 금액 (양수면 덜 씀, 월간 통계와 같은 규칙)", example = "5000")
        long comparedToLastMonth,
        @Schema(description = "그 달 포함 최근 6개월 (오래된 순)")
        List<MonthAmount> recentMonths,
        @Schema(description = "최근 6개월 평균 (버림)", example = "98000")
        long average,
        @Schema(description = "그 달 이 카테고리 내역 (날짜 내림차순, 같은 날은 최신 등록순)")
        List<TransactionResponse> transactions
) {

    public record MonthAmount(
            @Schema(type = "string", example = "2026-12")
            YearMonth yearMonth,
            @Schema(example = "120000")
            long amount
    ) {
    }
}
