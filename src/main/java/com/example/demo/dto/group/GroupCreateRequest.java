package com.example.demo.dto.group;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record GroupCreateRequest(
        @Schema(description = "방 이름 (1~20자)", example = "우리의 절약방")
        @NotBlank(message = "방 이름을 입력해 주세요.")
        @Size(max = GroupCreateRequest.MAX_NAME_LENGTH, message = "방 이름은 최대 20자까지 입력할 수 있어요.")
        String name,

        @Schema(description = "썸네일 URL (선택, 없으면 기본 썸네일)", example = "https://cdn.example.com/thumb.png")
        @Size(max = GroupCreateRequest.MAX_URL_LENGTH, message = "썸네일 주소는 최대 500자까지 저장할 수 있어요.")
        String thumbnailUrl
) {
    public static final int MAX_NAME_LENGTH = 20;
    public static final int MAX_URL_LENGTH = 500;
}
