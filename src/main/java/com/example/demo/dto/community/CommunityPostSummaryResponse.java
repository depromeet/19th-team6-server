package com.example.demo.dto.community;

import com.example.demo.entity.community.CommunityTopic;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

public record CommunityPostSummaryResponse(
        @Schema(description = "글 id", example = "1")
        Long id,
        @Schema(description = "주제", example = "SAVING_TIP")
        CommunityTopic topic,
        @Schema(description = "제목", example = "편의점 대신 장보기로 한 달 10만 원 아낀 후기")
        String title,
        @Schema(description = "내용 미리보기 (앞 100자)", example = "주말마다 마트에서 일주일 치 장을 봤어요.")
        String contentPreview,
        @Schema(description = "첫 사진 (없으면 null)", nullable = true)
        String thumbnailUrl,
        @Schema(description = "사진 수", example = "2")
        int imageCount,
        @Schema(description = "댓글 수 (답글 포함)", example = "4")
        long commentCount,
        @Schema(description = "작성 시각 (한국 시간)")
        LocalDateTime createdAt
) {

    public static final int PREVIEW_LENGTH = 100;

    /** 앞 100자 (코드 포인트 기준이라 이모지가 잘리지 않는다) */
    public static String preview(String content) {
        if (content.codePointCount(0, content.length()) <= PREVIEW_LENGTH) {
            return content;
        }
        return content.substring(0, content.offsetByCodePoints(0, PREVIEW_LENGTH));
    }
}
