package com.example.demo.dto.stats;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.YearMonth;
import java.util.List;

public record MonthlyStatsResponse(
        @Schema(type = "string", example = "2026-12")
        YearMonth yearMonth,
        @Schema(description = "그 달 총지출", example = "342000")
        long totalExpense,
        @Schema(description = """
                지난달 같은 기간 지출 - 이번 달 지출 (양수면 덜 씀).
                이번 달이면 지난달 1일~오늘과 같은 날짜(지난달이 더 짧으면 말일)까지, 지난 달이면 그 전달 전체와 비교""",
                example = "12000")
        long comparedToLastMonth,
        @Schema(description = "카테고리별 지출 (금액 큰 순, 지출 0인 카테고리 제외)")
        List<CategoryAmount> categories
) {

    public record CategoryAmount(
            @Schema(example = "1")
            Long categoryId,
            @Schema(example = "식비")
            String name,
            @Schema(example = "food", nullable = true)
            String iconKey,
            @Schema(example = "120000")
            long amount,
            @Schema(description = "총지출 대비 비율 (정수 %, 버림)", example = "35")
            int ratio
    ) {
    }
}
