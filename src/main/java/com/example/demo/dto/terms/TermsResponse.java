package com.example.demo.dto.terms;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;

public record TermsResponse(
        @Schema(description = "약관 종류", example = "SERVICE")
        TermsType type,
        @Schema(description = "문서 제목", example = "서비스 이용약관")
        String title,
        @Schema(description = "시행일 (yyyy-MM-dd)", type = "string", example = "2027-01-01")
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd")
        LocalDate effectiveDate,
        @Schema(description = "조항 목록 (순서대로)")
        List<TermsArticleResponse> articles
) {

    public TermsResponse {
        articles = articles == null ? List.of() : List.copyOf(articles);
    }
}
