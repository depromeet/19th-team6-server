package com.example.demo.dto.transaction;

import com.example.demo.entity.transaction.TransactionType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CategoryCreateRequest(
        @Schema(description = "카테고리 타입", example = "EXPENSE")
        @NotNull(message = "카테고리 타입은 필수입니다.")
        TransactionType type,

        @Schema(description = "카테고리 이름 (최대 20자)", example = "데이트")
        @NotBlank(message = "카테고리 이름은 필수입니다.")
        @Size(max = 20, message = "카테고리 이름은 최대 20자까지 입력할 수 있어요.")
        String name,

        @Schema(description = "아이콘 키 (최대 30자)", example = "heart")
        @Size(max = 30, message = "아이콘 키는 최대 30자입니다.")
        String iconKey
) {
}
