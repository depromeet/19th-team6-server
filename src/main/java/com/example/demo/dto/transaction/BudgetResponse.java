package com.example.demo.dto.transaction;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.YearMonth;

public record BudgetResponse(
        @Schema(type = "string", example = "2026-12")
        YearMonth yearMonth,
        Integer budgetAmount,
        @Schema(description = "하루 목표 (1원 미만 버림)")
        Integer dailyGoal,
        @Schema(description = "남은 예산 (음수면 초과)")
        Long remainingBudget
) {
}
