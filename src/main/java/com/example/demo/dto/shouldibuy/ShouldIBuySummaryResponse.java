package com.example.demo.dto.shouldibuy;

import com.example.demo.entity.shouldibuy.ShouldIBuyType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;

public record ShouldIBuySummaryResponse(
        @Schema(description = "살까말까 id", example = "1")
        Long id,
        @Schema(description = "유형", example = "BUY_OR_NOT")
        ShouldIBuyType type,
        @Schema(description = "제목", example = "에어팟 살까 말까")
        String title,
        @Schema(description = "이유", nullable = true)
        String content,
        @Schema(description = "작성자")
        ShouldIBuyAuthorResponse author,
        @Schema(description = "상품 (A, B 순서)")
        List<ShouldIBuyProductResponse> products,
        @Schema(description = "전체 투표 수", example = "5")
        int voteCount,
        @Schema(description = "사 투표 수 (살까 말까)", example = "3")
        int buyCount,
        @Schema(description = "사지마 투표 수 (살까 말까)", example = "2")
        int notBuyCount,
        @Schema(description = "내 투표 (투표 안 했으면 null)", nullable = true)
        MyVoteResponse myChoice,
        @Schema(description = "내 글인지", example = "false")
        boolean isMine,
        @Schema(description = "OPEN(투표 중) / DECIDING(시간 지남, 결정 전) / DECIDED(결정함)", example = "OPEN")
        ShouldIBuyState status,
        @Schema(description = "마감 시간 (한국 시간)")
        LocalDateTime closesAt,
        @Schema(description = "댓글 수 (답글 포함)", example = "4")
        long commentCount,
        @Schema(description = "결정 (결정 전이면 null)", nullable = true)
        DecisionOutcome decision,
        @Schema(description = "산 상품 id (BOUGHT 일 때)", nullable = true)
        Long purchasedProductId,
        @Schema(description = "결정할 때 남긴 한마디", nullable = true)
        String closingMessage,
        @Schema(description = "커뮤니티에 공개된 글인지", example = "false")
        boolean community
) {
}
