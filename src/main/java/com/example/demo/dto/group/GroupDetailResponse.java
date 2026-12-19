package com.example.demo.dto.group;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

public record GroupDetailResponse(
        @Schema(description = "그룹 id", example = "1")
        Long id,
        @Schema(description = "방 이름", example = "우리의 절약방")
        String name,
        @Schema(description = "썸네일 URL (null 이면 기본 썸네일)", nullable = true)
        String thumbnailUrl,
        @Schema(description = "초대코드", example = "SAVE4821")
        String inviteCode,
        @Schema(description = "인원 수", example = "3")
        int memberCount,
        @Schema(description = "멤버 (나를 맨 앞에, 나머지는 들어온 순서)")
        List<GroupMemberResponse> members,
        @Schema(description = "이 방의 내 설정")
        GroupSettingsResponse mySettings
) {
}
