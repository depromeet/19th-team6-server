package com.example.demo.dto.shouldibuy;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record ShouldIBuyDetailResponse(
        @Schema(description = "살까말까")
        ShouldIBuySummaryResponse shouldIBuy,
        @Schema(description = "올라온 그룹 중 작성자와 내가 함께 속한 그룹")
        List<ShouldIBuyGroupResponse> sharedGroups
) {
}
