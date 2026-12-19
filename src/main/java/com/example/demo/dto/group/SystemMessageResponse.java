package com.example.demo.dto.group;

import io.swagger.v3.oas.annotations.media.Schema;

/** 시스템 메시지 문구 재료. 문구는 iOS 가 type 과 함께 조합한다. */
public record SystemMessageResponse(
        @Schema(description = "만든 / 들어온 / 나간 사람 닉네임", example = "뭉치")
        String nickname,
        @Schema(description = "그룹 이름 (조회 시점)", example = "우리의 절약방")
        String groupName
) {
}
