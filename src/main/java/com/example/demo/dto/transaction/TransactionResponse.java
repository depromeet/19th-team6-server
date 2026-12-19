package com.example.demo.dto.transaction;

import com.example.demo.entity.transaction.Transaction;
import com.example.demo.entity.transaction.TransactionCategory;
import com.example.demo.entity.transaction.TransactionType;
import java.time.LocalDate;

public record TransactionResponse(
        Long id,
        TransactionType type,
        Long categoryId,
        String categoryName,
        String categoryIconKey,
        String content,
        int amount,
        LocalDate date
) {

    public static TransactionResponse from(Transaction transaction) {
        TransactionCategory category = transaction.getCategory();
        return new TransactionResponse(transaction.getId(), transaction.getType(), category.getId(),
                category.getName(), category.getIconKey(), transaction.getContent(), transaction.getAmount(),
                transaction.getDate());
    }
}
