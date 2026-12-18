package com.example.demo.dto.transaction;

import com.example.demo.entity.transaction.Transaction;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.YearMonth;

public record BudgetUpdateRequest(
        @Schema(description = "목표를 설정할 달 (이번 달 또는 미래 달)", type = "string", example = "2026-12")
        @NotNull(message = "목표를 설정할 달은 필수입니다.")
        YearMonth yearMonth,

        @Schema(description = "이달 목표 금액 (0 ~ 99,999,999)", example = "450000")
        @NotNull(message = "목표 금액은 필수입니다.")
        @Min(value = 0, message = "목표 금액은 0 이상이어야 합니다.")
        @Max(value = Transaction.MAX_AMOUNT, message = "최대 99,999,999원까지 입력할 수 있어요.")
        Integer budgetAmount
) {
}
