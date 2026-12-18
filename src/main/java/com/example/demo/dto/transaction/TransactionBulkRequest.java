package com.example.demo.dto.transaction;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;

public record TransactionBulkRequest(
        @Schema(description = "등록할 내역 (1 ~ 20건, 전부 성공하거나 전부 실패)")
        @NotEmpty(message = "등록할 내역이 없습니다.")
        @Size(max = TransactionBulkRequest.MAX_SIZE, message = "한 번에 최대 20건까지 등록할 수 있어요.")
        List<@Valid TransactionRequest> transactions
) {

    public static final int MAX_SIZE = 20;
}
