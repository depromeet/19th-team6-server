package com.example.demo.dto.group;

import com.example.demo.entity.group.GroupMember;
import io.swagger.v3.oas.annotations.media.Schema;

public record GroupSettingsResponse(
        @Schema(description = "알림 받기", example = "true")
        boolean notificationEnabled,
        @Schema(description = "일일소비 자동 업데이트", example = "true")
        boolean dailyShareEnabled
) {

    public static GroupSettingsResponse from(GroupMember groupMember) {
        return new GroupSettingsResponse(groupMember.isNotificationEnabled(), groupMember.isDailyShareEnabled());
    }
}
