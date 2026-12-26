package com.example.demo.controller.report;

import com.example.demo.dto.report.ReportRequest;
import com.example.demo.global.exception.ErrorResponse;
import com.example.demo.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Report", description = "신고 API")
public interface ReportApi {

    @Operation(summary = "신고", description = """
            커뮤니티 글 · 댓글, 살까말까 글 · 댓글을 신고합니다. 살까말까는 내가 볼 수 있는 글 · 댓글만 신고할 수 있습니다.
            신고가 5건 이상 쌓이면 커뮤니티 피드 · 검색 · 상세 · 댓글 목록에서 작성자 본인을 뺀 모두에게 숨겨집니다.
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "신고 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 입력값 오류 / R002 내 글 · 댓글",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "R001 없거나 볼 수 없는 대상",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "R003 이미 신고함",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<Void> report(Long memberId, ReportRequest request);
}
