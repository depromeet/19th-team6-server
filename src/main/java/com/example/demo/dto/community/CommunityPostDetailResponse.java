package com.example.demo.dto.community;

import com.example.demo.entity.community.CommunityTopic;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;

public record CommunityPostDetailResponse(
        @Schema(description = "글 id", example = "1")
        Long id,
        @Schema(description = "작성자")
        CommunityAuthorResponse author,
        @Schema(description = "내 글인지", example = "false")
        boolean isMine,
        @Schema(description = "주제", example = "SAVING_TIP")
        CommunityTopic topic,
        @Schema(description = "제목", example = "편의점 대신 장보기로 한 달 10만 원 아낀 후기")
        String title,
        @Schema(description = "내용")
        String content,
        @Schema(description = "사진 URL (순서대로, 없으면 빈 배열)")
        List<String> imageUrls,
        @Schema(description = "댓글 수 (답글 포함)", example = "4")
        long commentCount,
        @Schema(description = "내가 북마크했는지", example = "false")
        boolean isBookmarked,
        @Schema(description = "작성 시각 (한국 시간)")
        LocalDateTime createdAt
) {
}
