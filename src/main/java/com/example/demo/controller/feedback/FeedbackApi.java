package com.example.demo.controller.feedback;

import com.example.demo.dto.feedback.FeedbackRequest;
import com.example.demo.global.exception.ErrorResponse;
import com.example.demo.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Feedback", description = "의견 보내기 API")
public interface FeedbackApi {

    @Operation(summary = "의견 보내기", description = "종류와 내용(1~500자)을 보냅니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "전송 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 종류 누락 · 잘못된 값 / 내용 비었거나 500자 초과",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<Void> send(Long memberId, FeedbackRequest request);
}
