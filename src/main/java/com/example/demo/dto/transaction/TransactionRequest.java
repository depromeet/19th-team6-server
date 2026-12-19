package com.example.demo.dto.transaction;

import com.example.demo.entity.transaction.Transaction;
import com.example.demo.entity.transaction.TransactionType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

/**
 * 내역 등록 / 수정 요청. content 글자 수(최대 20자)는 이모지를 1자로 세기 위해 서비스에서 코드 포인트 기준으로 검사한다.
 */
public record TransactionRequest(
        @Schema(description = "지출/수입", example = "EXPENSE")
        @NotNull(message = "내역 타입은 필수입니다.")
        TransactionType type,

        @Schema(description = "카테고리 id (type 과 같은 타입이어야 함)", example = "1")
        @NotNull(message = "카테고리는 필수입니다.")
        Long categoryId,

        @Schema(description = "내용 (최대 20자)", example = "편의점")
        @NotBlank(message = "내용을 입력해 주세요.")
        String content,

        @Schema(description = "금액 (1 ~ 99,999,999)", example = "3000")
        @NotNull(message = "금액은 필수입니다.")
        @Min(value = 1, message = "금액은 0보다 커야 합니다.")
        @Max(value = Transaction.MAX_AMOUNT, message = "최대 99,999,999원까지 입력할 수 있어요.")
        Integer amount,

        @Schema(description = "날짜", example = "2026-12-18")
        @NotNull(message = "날짜는 필수입니다.")
        LocalDate date
) {
}
