package com.example.demo.dto.notice;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record NoticeListResponse(
        @Schema(description = "공지 (최신순)")
        List<NoticeSummaryResponse> items,
        @Schema(description = "현재 페이지 (0부터)", example = "0")
        int page,
        @Schema(description = "페이지 크기", example = "20")
        int size,
        @Schema(description = "전체 공지 수", example = "3")
        long totalCount,
        @Schema(description = "다음 페이지가 있는지", example = "false")
        boolean hasNext
) {
}
