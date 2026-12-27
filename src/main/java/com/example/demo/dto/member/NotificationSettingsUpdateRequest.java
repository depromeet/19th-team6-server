package com.example.demo.dto.member;

import io.swagger.v3.oas.annotations.media.Schema;

/** 보낸 항목만 바꾼다 (빠지거나 null 인 항목은 그대로). */
public record NotificationSettingsUpdateRequest(
        @Schema(description = "내 살까말까 투표 결과", nullable = true, example = "true")
        Boolean shouldIBuyResult,
        @Schema(description = "친구의 새 살까말까", nullable = true)
        Boolean friendShouldIBuy,
        @Schema(description = "그룹 새 메시지", nullable = true)
        Boolean groupMessage,
        @Schema(description = "내 글에 달린 댓글", nullable = true)
        Boolean commentOnMyPost,
        @Schema(description = "받은 공감", nullable = true)
        Boolean receivedLike,
        @Schema(description = "기록 알림", nullable = true, example = "true")
        Boolean recordReminder,
        @Schema(description = "월말 결산", nullable = true)
        Boolean monthlyRecap
) {
}
