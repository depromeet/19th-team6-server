package com.example.demo.dto.group;

import io.swagger.v3.oas.annotations.media.Schema;

public record TransactionShareResponse(
        @Schema(description = "보낸 그룹 id", example = "1")
        Long groupId,
        @Schema(description = "그 그룹에 보낸 소비 공유 카드")
        ChatMessageResponse message
) {
}
