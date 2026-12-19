package com.example.demo.dto.group;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record ReadRequest(
        @Schema(description = "어디까지 읽었는지 (이 방의 메시지 id)", example = "120")
        @NotNull(message = "메시지 id 를 입력해 주세요.")
        Long messageId
) {
}
