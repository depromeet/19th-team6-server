package com.example.demo.dto.group;

import com.example.demo.dto.shouldibuy.DecisionOutcome;
import com.example.demo.dto.shouldibuy.ShouldIBuyState;
import com.example.demo.entity.shouldibuy.ShouldIBuyType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;

/** 채팅의 살까말까 카드 (조회 시점 상태). 삭제된 글은 deleted=true 이고 id 외에는 비운다 (products 는 빈 목록). */
public record ShouldIBuyCardResponse(
        @Schema(description = "살까말까 id (작성자가 탈퇴해서 지워진 글이면 null)", example = "1", nullable = true)
        Long id,
        @Schema(description = "삭제된 글인지", example = "false")
        boolean deleted,
        @Schema(description = "유형", nullable = true)
        ShouldIBuyType type,
        @Schema(description = "제목", nullable = true)
        String title,
        @Schema(description = "OPEN / DECIDING / DECIDED", nullable = true)
        ShouldIBuyState status,
        @Schema(description = "전체 투표 수", nullable = true)
        Integer voteCount,
        @Schema(description = "마감 시간", nullable = true)
        LocalDateTime closesAt,
        @Schema(description = "결정 (결정 전이면 null)", nullable = true)
        DecisionOutcome decision,
        @Schema(description = "산 상품 id (BOUGHT 일 때)", nullable = true)
        Long purchasedProductId,
        @Schema(description = "결정한 시각 (결정 전이면 null)", nullable = true)
        LocalDateTime closedAt,
        @Schema(description = "상품 (순서대로, 살까 말까 1개 / 뭐 살까 2개)")
        List<ShouldIBuyCardProductResponse> products
) {

    public static ShouldIBuyCardResponse deleted(Long id) {
        return new ShouldIBuyCardResponse(id, true, null, null, null, null, null, null, null, null, List.of());
    }
}
