package com.example.demo.dto.transaction;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.YearMonth;

public record BudgetAmountResponse(
        @Schema(type = "string", example = "2026-12")
        YearMonth yearMonth,
        @Schema(description = "이달 목표 금액 (목표를 정한 적이 없으면 null)", example = "450000", nullable = true)
        Integer budgetAmount
) {
}
