package com.example.demo.dto.transaction;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

public record MonthlyLedgerResponse(
        @Schema(type = "string", example = "2026-12")
        YearMonth yearMonth,
        @Schema(description = "이달 목표 (미설정이면 null)", example = "450000")
        Integer budgetAmount,
        @Schema(description = "하루 목표 = 이달 목표 ÷ 그 달 일수, 1원 미만 버림 (미설정이면 null)", example = "14516")
        Integer dailyGoal,
        @Schema(description = "남은 예산 = 이달 목표 - 한 달 지출, 음수면 초과 (미설정이면 null)", example = "108000")
        Long remainingBudget,
        @Schema(description = "한 달 지출", example = "342000")
        long totalExpense,
        @Schema(description = "한 달 수입", example = "750000")
        long totalIncome,
        @Schema(description = "기록이 있는 날짜별 합계 (달력용, 날짜 오름차순). 없는 날은 지출 0원")
        List<Day> days
) {

    public record Day(
            LocalDate date,
            long expense,
            long income,
            @Schema(description = "그날 지출이 하루 목표 이하면 true, 초과면 false, 목표 미설정이면 null")
            Boolean goalAchieved
    ) {
    }
}
