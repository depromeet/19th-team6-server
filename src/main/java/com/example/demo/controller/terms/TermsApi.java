package com.example.demo.controller.terms;

import com.example.demo.dto.terms.TermsResponse;
import com.example.demo.global.exception.ErrorResponse;
import com.example.demo.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Terms", description = "이용약관 · 개인정보처리방침 API")
public interface TermsApi {

    @Operation(summary = "약관 조회", description = "로그인 없이 호출할 수 있다. type 은 SERVICE(서비스 이용약관) · PRIVACY(개인정보처리방침).")
    @SecurityRequirements
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "TM001 없는 약관 종류",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<TermsResponse> getTerms(
            @Parameter(description = "약관 종류", schema = @Schema(allowableValues = {"SERVICE", "PRIVACY"})) String type);
}
