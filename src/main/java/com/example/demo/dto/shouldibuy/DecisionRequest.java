package com.example.demo.dto.shouldibuy;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DecisionRequest(
        @Schema(description = "BOUGHT(샀어요) / NOT_BOUGHT(안 샀어요)", example = "BOUGHT")
        @NotNull(message = "결정을 선택해 주세요.")
        DecisionOutcome outcome,

        @Schema(description = "산 상품 id. '뭐 살까'에서 BOUGHT 면 필수, '살까 말까'는 생략하면 그 상품", example = "10",
                nullable = true)
        Long productId,

        @Schema(description = "멤버들에게 한마디 (선택, 100자)", example = "다들 고마워!", nullable = true)
        @Size(max = 100, message = "한마디는 최대 100자까지 입력할 수 있어요.")
        String message
) {
}
