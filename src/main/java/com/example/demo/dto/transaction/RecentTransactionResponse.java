package com.example.demo.dto.transaction;

import com.example.demo.repository.transaction.RecentTransactionRow;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

/** 내역 추가 화면에서 카테고리를 고르면 칩으로 보여 주는 이전 소비내역 */
public record RecentTransactionResponse(
        @Schema(description = "이 (내용, 금액)으로 마지막 기록한 내역의 id", example = "42")
        Long id,

        @Schema(description = "내용", example = "학식")
        String content,

        @Schema(description = "금액", example = "5500")
        int amount,

        @Schema(description = "이 (내용, 금액)으로 마지막 기록한 날짜", example = "2026-12-18")
        LocalDate lastUsedDate
) {

    public static RecentTransactionResponse from(RecentTransactionRow row) {
        return new RecentTransactionResponse(row.id(), row.content(), row.amount(), row.lastUsedDate());
    }
}
