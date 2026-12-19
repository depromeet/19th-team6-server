package com.example.demo.dto.group;

import io.swagger.v3.oas.annotations.media.Schema;

/** 보낸 값만 바꾼다 (null 이면 그대로). */
public record GroupSettingsRequest(
        @Schema(description = "알림 받기", example = "true", nullable = true)
        Boolean notificationEnabled,

        @Schema(description = "일일소비 자동 업데이트", example = "false", nullable = true)
        Boolean dailyShareEnabled
) {
}
