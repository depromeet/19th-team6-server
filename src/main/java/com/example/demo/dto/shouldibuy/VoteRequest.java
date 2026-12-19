package com.example.demo.dto.shouldibuy;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record VoteRequest(
        @Schema(description = "BUY / NOT_BUY (살까 말까), PRODUCT (뭐 살까)", example = "BUY")
        @NotNull(message = "투표를 선택해 주세요.")
        VoteChoice type,

        @Schema(description = "type 이 PRODUCT 일 때 상품 id", example = "10", nullable = true)
        Long productId
) {
}
