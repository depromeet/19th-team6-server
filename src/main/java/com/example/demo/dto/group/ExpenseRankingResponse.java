package com.example.demo.dto.group;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

public record ExpenseRankingResponse(
        @Schema(description = "기준 날짜 (한국 시간 어제)", example = "2026-12-19")
        LocalDate date,
        @Schema(description = "지출 많은 순 최대 9명. 0원 / 기록 없음은 빠진다")
        List<ExpenseRankResponse> rankings
) {
}
