package com.example.demo.dto.transaction;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record CategoryListResponse(
        @Schema(description = "지출 카테고리 (sortOrder 순, '기타'는 마지막)")
        List<CategoryResponse> expense,
        @Schema(description = "수입 카테고리 (sortOrder 순, '기타'는 마지막)")
        List<CategoryResponse> income
) {
}
