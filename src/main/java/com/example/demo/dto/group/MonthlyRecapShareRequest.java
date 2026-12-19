package com.example.demo.dto.group;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.time.YearMonth;

public record MonthlyRecapShareRequest(
        @Schema(description = "결산할 달", example = "2026-12", type = "string")
        @NotNull(message = "결산할 달을 입력해 주세요.")
        YearMonth yearMonth
) {
}
