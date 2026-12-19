package com.example.demo.dto.group;

import com.example.demo.entity.transaction.Transaction;
import com.example.demo.entity.transaction.TransactionCategory;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;

/** 소비 공유 카드에 담긴 내역 (조회 시점 값) */
public record SharedTransactionResponse(
        @Schema(description = "내역 id", example = "100")
        Long transactionId,
        @Schema(description = "카테고리 이름", example = "식비")
        String categoryName,
        @Schema(description = "카테고리 아이콘 키", example = "food")
        String categoryIconKey,
        @Schema(description = "내용", example = "학식")
        String content,
        @Schema(description = "금액", example = "5500")
        int amount,
        @Schema(description = "날짜", example = "2026-12-18")
        LocalDate date
) {

    public static SharedTransactionResponse from(Transaction transaction) {
        TransactionCategory category = transaction.getCategory();
        return new SharedTransactionResponse(transaction.getId(), category.getName(), category.getIconKey(),
                transaction.getContent(), transaction.getAmount(), transaction.getDate());
    }
}
