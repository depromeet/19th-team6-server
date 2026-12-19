package com.example.demo.dto.group;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record TransactionCardResponse(
        @Schema(description = "담긴 내역이 전부 삭제됐는지", example = "false")
        boolean deleted,
        @Schema(description = "남은 내역 (삭제된 내역은 빠짐, 날짜순)")
        List<SharedTransactionResponse> items
) {
}
