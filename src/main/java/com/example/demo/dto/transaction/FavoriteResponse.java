package com.example.demo.dto.transaction;

import com.example.demo.entity.transaction.FavoriteTransaction;
import com.example.demo.entity.transaction.TransactionCategory;
import com.example.demo.entity.transaction.TransactionType;
import io.swagger.v3.oas.annotations.media.Schema;

public record FavoriteResponse(
        Long id,
        TransactionType type,
        Long categoryId,
        String categoryName,
        String categoryIconKey,
        @Schema(description = "기본 카테고리 여부 (true 면 수정/삭제 불가)")
        boolean categoryIsDefault,
        String content,
        int amount
) {

    public static FavoriteResponse from(FavoriteTransaction favorite) {
        TransactionCategory category = favorite.getCategory();
        return new FavoriteResponse(favorite.getId(), category.getType(), category.getId(), category.getName(),
                category.getIconKey(), category.isDefault(), favorite.getContent(), favorite.getAmount());
    }
}
