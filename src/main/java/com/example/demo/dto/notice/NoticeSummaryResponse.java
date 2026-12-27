package com.example.demo.dto.notice;

import com.example.demo.entity.notice.Notice;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

public record NoticeSummaryResponse(
        @Schema(description = "공지 id", example = "1")
        Long id,
        @Schema(description = "제목", example = "뭉치 1.0.1 업데이트 안내")
        String title,
        @Schema(description = "작성 시각")
        LocalDateTime createdAt
) {

    public static NoticeSummaryResponse from(Notice notice) {
        return new NoticeSummaryResponse(notice.getId(), notice.getTitle(), notice.getCreatedAt());
    }
}
