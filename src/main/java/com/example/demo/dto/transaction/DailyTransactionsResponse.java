package com.example.demo.dto.transaction;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

public record DailyTransactionsResponse(
        LocalDate date,
        @Schema(description = "그날 지출 합계")
        long totalExpense,
        @Schema(description = "그날 수입 합계")
        long totalIncome,
        @Schema(description = "그날 내역 (최신 등록순)")
        List<TransactionResponse> transactions
) {
}
