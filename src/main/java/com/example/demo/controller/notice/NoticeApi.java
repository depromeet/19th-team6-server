package com.example.demo.controller.notice;

import com.example.demo.dto.notice.NoticeDetailResponse;
import com.example.demo.dto.notice.NoticeListResponse;
import com.example.demo.global.exception.ErrorResponse;
import com.example.demo.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Notice", description = "공지사항 API")
public interface NoticeApi {

    @Operation(summary = "공지사항 목록", description = "최신순. page 는 0부터, size 는 1~50 (기본 20).")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 page · size 범위 오류",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<NoticeListResponse> getNotices(@Parameter(description = "페이지 (0부터)", example = "0") int page,
                                               @Parameter(description = "페이지 크기 (1~50)", example = "20") int size);

    @Operation(summary = "공지사항 상세")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "N001 없는 공지",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<NoticeDetailResponse> getNotice(Long noticeId);
}
