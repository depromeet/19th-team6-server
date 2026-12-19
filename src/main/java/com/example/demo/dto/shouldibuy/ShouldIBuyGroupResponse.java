package com.example.demo.dto.shouldibuy;

import com.example.demo.entity.group.GroupRoom;
import io.swagger.v3.oas.annotations.media.Schema;

public record ShouldIBuyGroupResponse(
        @Schema(description = "그룹 id", example = "1")
        Long groupId,
        @Schema(description = "방 이름", example = "우리의 절약방")
        String name,
        @Schema(description = "썸네일 URL", nullable = true)
        String thumbnailUrl
) {

    public static ShouldIBuyGroupResponse from(GroupRoom group) {
        return new ShouldIBuyGroupResponse(group.getId(), group.getName(), group.getThumbnailUrl());
    }
}
