package com.example.demo.dto.group;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.YearMonth;

public record MonthlyRecapCardResponse(
        @Schema(description = "결산한 달", example = "2026-12", type = "string")
        YearMonth yearMonth,
        @Schema(description = "아낀 금액 (목표 - 지출, 초과 지출이면 음수)", example = "52000")
        long savedAmount
) {
}
