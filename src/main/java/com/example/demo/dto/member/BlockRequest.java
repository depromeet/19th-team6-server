package com.example.demo.dto.member;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record BlockRequest(
        @Schema(description = "차단할 회원 id (커뮤니티 글 · 댓글 작성자의 memberId)", example = "7")
        @NotNull(message = "차단할 회원을 선택해 주세요.")
        Long memberId
) {
}
