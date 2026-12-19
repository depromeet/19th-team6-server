package com.example.demo.dto.transaction;

import com.example.demo.entity.transaction.Transaction;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * 즐겨찾기 추가. transactionId 를 주면 그 내역의 카테고리 · 내용 · 금액으로 만들고 (나머지 필드 무시),
 * 없으면 categoryId · content · amount 로 직접 만든다.
 */
public record FavoriteCreateRequest(
        @Schema(description = "기존 내역에서 추가할 때 내역 id", example = "100")
        Long transactionId,

        @Schema(description = "직접 추가: 카테고리 id", example = "1")
        Long categoryId,

        @Schema(description = "직접 추가: 내용 (최대 20자)", example = "학식")
        String content,

        @Schema(description = "직접 추가: 금액 (1 ~ 99,999,999)", example = "5500")
        @Min(value = 1, message = "금액은 0보다 커야 합니다.")
        @Max(value = Transaction.MAX_AMOUNT, message = "최대 99,999,999원까지 입력할 수 있어요.")
        Integer amount
) {
}
