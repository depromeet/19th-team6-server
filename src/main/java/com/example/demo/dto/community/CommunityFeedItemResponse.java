package com.example.demo.dto.community;

import io.swagger.v3.oas.annotations.media.Schema;

/** type 에 맞는 쪽만 채운다 (POST → post, SHOULD_I_BUY → shouldIBuy). */
public record CommunityFeedItemResponse(
        @Schema(description = "항목 종류", example = "POST")
        CommunityFeedItemType type,
        @Schema(description = "일반 글 (type = POST)", nullable = true)
        CommunityPostSummaryResponse post,
        @Schema(description = "살까말까 (type = SHOULD_I_BUY)", nullable = true)
        CommunityShouldIBuySummaryResponse shouldIBuy
) {

    public static CommunityFeedItemResponse of(CommunityPostSummaryResponse post) {
        return new CommunityFeedItemResponse(CommunityFeedItemType.POST, post, null);
    }

    public static CommunityFeedItemResponse of(CommunityShouldIBuySummaryResponse shouldIBuy) {
        return new CommunityFeedItemResponse(CommunityFeedItemType.SHOULD_I_BUY, null, shouldIBuy);
    }
}
