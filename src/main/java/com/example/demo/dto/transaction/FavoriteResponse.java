package com.example.demo.dto.transaction;

import com.example.demo.entity.transaction.FavoriteTransaction;
import com.example.demo.entity.transaction.TransactionCategory;
import com.example.demo.entity.transaction.TransactionType;

public record FavoriteResponse(
        Long id,
        TransactionType type,
        Long categoryId,
        String categoryName,
        String categoryIconKey,
        String content,
        int amount
) {

    public static FavoriteResponse from(FavoriteTransaction favorite) {
        TransactionCategory category = favorite.getCategory();
        return new FavoriteResponse(favorite.getId(), category.getType(), category.getId(), category.getName(),
                category.getIconKey(), favorite.getContent(), favorite.getAmount());
    }
}
