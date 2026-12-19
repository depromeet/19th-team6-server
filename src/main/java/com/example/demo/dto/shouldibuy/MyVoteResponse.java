package com.example.demo.dto.shouldibuy;

import com.example.demo.entity.shouldibuy.ShouldIBuyVote;
import io.swagger.v3.oas.annotations.media.Schema;

public record MyVoteResponse(
        @Schema(description = "BUY / NOT_BUY / PRODUCT", example = "PRODUCT")
        VoteChoice type,
        @Schema(description = "PRODUCT 일 때 상품 id", nullable = true)
        Long productId
) {

    public static MyVoteResponse from(ShouldIBuyVote vote) {
        if (vote == null) {
            return null;
        }
        if (vote.getProduct() != null) {
            return new MyVoteResponse(VoteChoice.PRODUCT, vote.getProduct().getId());
        }
        return new MyVoteResponse(VoteChoice.valueOf(vote.getVoteType().name()), null);
    }
}
