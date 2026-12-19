package com.example.demo.dto.group;

import io.swagger.v3.oas.annotations.media.Schema;

/** 채팅 살까말까 카드의 상품 (조회 시점 값) */
public record ShouldIBuyCardProductResponse(
        @Schema(description = "상품 id", example = "10")
        Long id,
        @Schema(description = "상품명", nullable = true)
        String name,
        @Schema(description = "가격", example = "359000")
        int price,
        @Schema(description = "상품의 첫 사진 (사진이 없으면 null)", nullable = true)
        String thumbnailUrl
) {
}
