package com.example.demo.dto.transaction;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.YearMonth;
import java.util.List;

public record MonthlyTransactionsResponse(
        @Schema(type = "string", example = "2026-12")
        YearMonth yearMonth,
        @Schema(description = "그 달 지출 합계")
        long totalExpense,
        @Schema(description = "그 달 수입 합계")
        long totalIncome,
        @Schema(description = "그 달 내역 (날짜 내림차순, 같은 날은 최신 등록순)")
        List<TransactionResponse> transactions
) {
}
