package com.example.demo.dto.transaction;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record FavoriteListResponse(
        @Schema(description = "즐겨찾기 수", example = "10")
        int count,
        @Schema(description = "최대 개수", example = "14")
        int maxCount,
        @Schema(description = "즐겨찾기 (정렬 순서대로)")
        List<FavoriteResponse> favorites
) {
}
