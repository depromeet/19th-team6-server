package com.example.demo.dto.group;

import io.swagger.v3.oas.annotations.media.Schema;

public record ReadResponse(
        @Schema(description = "읽음 위치 (앞으로만 이동)", example = "120")
        Long lastReadMessageId,
        @Schema(description = "이 방의 안 읽은 메시지 수", example = "0")
        long unreadCount
) {
}
