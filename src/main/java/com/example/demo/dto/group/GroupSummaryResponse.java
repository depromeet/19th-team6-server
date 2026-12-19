package com.example.demo.dto.group;

import io.swagger.v3.oas.annotations.media.Schema;

public record GroupSummaryResponse(
        @Schema(description = "그룹 id", example = "1")
        Long id,
        @Schema(description = "방 이름", example = "우리의 절약방")
        String name,
        @Schema(description = "썸네일 URL (null 이면 기본 썸네일)", nullable = true)
        String thumbnailUrl,
        @Schema(description = "인원 수", example = "3")
        long memberCount,
        @Schema(description = "마지막 메시지", nullable = true)
        LastMessageResponse lastMessage,
        @Schema(description = "안 읽은 메시지 수 (99+ 표시는 클라이언트에서)", example = "4")
        long unreadCount,
        @Schema(description = "투표 진행 중인 살까말까가 있는지", example = "true")
        boolean hasOpenVote
) {
}
