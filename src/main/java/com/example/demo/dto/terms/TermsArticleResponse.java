package com.example.demo.dto.terms;

import io.swagger.v3.oas.annotations.media.Schema;

public record TermsArticleResponse(
        @Schema(description = "조항 제목", example = "제1조 (목적)")
        String title,
        @Schema(description = "조항 본문", example = "이 약관은 ...")
        String content
) {
}
