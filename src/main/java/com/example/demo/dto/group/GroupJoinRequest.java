package com.example.demo.dto.group;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record GroupJoinRequest(
        @Schema(description = "초대코드. 소문자 · 하이픈 · 공백은 허용 (save-4821 → SAVE4821)", example = "SAVE4821")
        @NotBlank(message = "초대코드를 입력해 주세요.")
        @Size(max = 30, message = "초대코드 형식이 올바르지 않아요.")
        String inviteCode
) {
}
