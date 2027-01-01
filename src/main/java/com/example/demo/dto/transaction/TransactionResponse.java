package com.example.demo.dto.transaction;

import com.example.demo.entity.transaction.Transaction;
import com.example.demo.entity.transaction.TransactionCategory;
import com.example.demo.entity.transaction.TransactionType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

public record TransactionResponse(
        Long id,
        TransactionType type,
        Long categoryId,
        String categoryName,
        String categoryIconKey,
        @Schema(description = "기본 카테고리 여부 (true 면 수정/삭제 불가)")
        boolean categoryIsDefault,
        String content,
        int amount,
        LocalDate date,
        @Schema(description = "공유된 그룹 (지금 내가 속한 그룹만, 그룹 id 순). 비어 있으면 나만 보는 내역")
        List<SharedGroupResponse> sharedGroups
) {

    /** 공유된 그룹이 없는 내역 (방금 등록한 내역 등) */
    public static TransactionResponse from(Transaction transaction) {
        return from(transaction, List.of());
    }

    public static TransactionResponse from(Transaction transaction, List<SharedGroupResponse> sharedGroups) {
        TransactionCategory category = transaction.getCategory();
        return new TransactionResponse(transaction.getId(), transaction.getType(), category.getId(),
                category.getName(), category.getIconKey(), category.isDefault(), transaction.getContent(),
                transaction.getAmount(), transaction.getDate(), sharedGroups);
    }
}
