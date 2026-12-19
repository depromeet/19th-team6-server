package com.example.demo.dto.transaction;

import com.example.demo.entity.transaction.TransactionCategory;
import com.example.demo.entity.transaction.TransactionType;
import io.swagger.v3.oas.annotations.media.Schema;

public record CategoryResponse(
        Long id,
        String name,
        String iconKey,
        TransactionType type,
        @Schema(description = "기본 카테고리 여부 (true 면 수정/삭제 불가)")
        boolean isDefault,
        @Schema(description = "타입별 '기타' 여부 (삭제된 카테고리의 내역이 옮겨 가는 곳)")
        boolean isFallback
) {

    public static CategoryResponse from(TransactionCategory category) {
        return new CategoryResponse(category.getId(), category.getName(), category.getIconKey(), category.getType(),
                category.isDefault(), category.isFallback());
    }
}
