package com.example.demo.dto.group;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record ChatMessageListResponse(
        @Schema(description = "메시지 (항상 오래된 순)")
        List<ChatMessageResponse> messages,
        @Schema(description = "조회한 방향에 메시지가 더 있는지 (beforeId · 기본: 더 오래된 쪽, afterId: 더 최신 쪽)",
                example = "true")
        boolean hasMore
) {
}
