package com.example.demo.dto.transaction;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.YearMonth;
import java.util.List;

public record MonthlyRecapResponse(
        @Schema(type = "string", example = "2026-12")
        YearMonth yearMonth,
        @Schema(description = "한 달 지출")
        long totalExpense,
        @Schema(description = "한 달 수입")
        long totalIncome,
        @Schema(description = "이달 목표 (미설정이면 null)")
        Integer budgetAmount,
        @Schema(description = "목표 대비 남은 금액 = 목표 - 지출, 음수면 초과 (미설정이면 null)")
        Long budgetDifference,
        @Schema(description = "목표 대비 사용률 % (지출 ÷ 목표 × 100, 소수점 버림. 미설정이거나 목표 0원이면 null)")
        Integer budgetUsageRate,
        @Schema(description = "목표 달성 판단 대상 일수 (지난 달은 그 달 전체, 이번 달은 오늘까지, 미래 달은 0)")
        int elapsedDays,
        @Schema(description = "하루 목표를 지킨 일수 (기록 없는 날은 0원으로 보고 달성. 목표 미설정이면 null)")
        Integer achievedDays,
        @Schema(description = "카테고리별 지출 합계 상위 (최대 5개, 금액 큰 순)")
        List<CategoryExpense> topCategories
) {

    public record CategoryExpense(
            Long categoryId,
            String categoryName,
            String categoryIconKey,
            long amount,
            @Schema(description = "한 달 지출 중 비율 % (소수점 버림)")
            int ratio
    ) {
    }
}
