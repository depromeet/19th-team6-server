package com.example.demo.dto.transaction;

import com.example.demo.repository.transaction.SharedGroupRow;
import io.swagger.v3.oas.annotations.media.Schema;

/** 내역 수정 시트의 "그룹에 공유: 우리의 절약방 외 1개" */
public record SharedGroupResponse(
        @Schema(description = "그룹 id", example = "1")
        Long groupId,
        @Schema(description = "그룹 이름", example = "우리의 절약방")
        String name,
        @Schema(description = "그룹 썸네일 URL", example = "https://cdn.example.com/group/1.png")
        String thumbnailUrl
) {

    public static SharedGroupResponse from(SharedGroupRow row) {
        return new SharedGroupResponse(row.groupId(), row.name(), row.thumbnailUrl());
    }
}
