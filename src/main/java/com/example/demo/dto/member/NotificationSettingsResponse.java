package com.example.demo.dto.member;

import com.example.demo.entity.member.NotificationSetting;
import io.swagger.v3.oas.annotations.media.Schema;

public record NotificationSettingsResponse(
        @Schema(description = "내 살까말까 투표 결과", example = "true")
        boolean shouldIBuyResult,
        @Schema(description = "친구의 새 살까말까", example = "true")
        boolean friendShouldIBuy,
        @Schema(description = "그룹 새 메시지", example = "true")
        boolean groupMessage,
        @Schema(description = "내 글에 달린 댓글", example = "false")
        boolean commentOnMyPost,
        @Schema(description = "받은 공감", example = "true")
        boolean receivedLike,
        @Schema(description = "기록 알림", example = "false")
        boolean recordReminder,
        @Schema(description = "월말 결산", example = "true")
        boolean monthlyRecap
) {

    public static NotificationSettingsResponse from(NotificationSetting setting) {
        return new NotificationSettingsResponse(setting.isShouldIBuyResult(), setting.isFriendShouldIBuy(),
                setting.isGroupMessage(), setting.isCommentOnMyPost(), setting.isReceivedLike(),
                setting.isRecordReminder(), setting.isMonthlyRecap());
    }
}
