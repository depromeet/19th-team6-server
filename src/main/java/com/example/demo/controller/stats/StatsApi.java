package com.example.demo.controller.stats;

import com.example.demo.dto.stats.CategoryStatsResponse;
import com.example.demo.dto.stats.MonthlyStatsResponse;
import com.example.demo.dto.stats.ShouldIBuyStatsResponse;
import com.example.demo.global.exception.ErrorResponse;
import com.example.demo.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.YearMonth;

@Tag(name = "Stats", description = "통계 탭 API (월간 지출, 살까말까로 아낀 금액, 카테고리 상세)")
public interface StatsApi {

    @Operation(summary = "월간 통계", description = """
            그 달 총지출, 지난달 같은 기간 대비 차이(양수면 덜 씀), 카테고리별 지출(금액 큰 순, 0원 제외, 비율은 정수 % 버림)을 조회합니다.
            "같은 기간": 이번 달이면 지난달 1일~오늘과 같은 날짜(지난달이 더 짧으면 말일)까지, 지난 달이면 그 전달 전체와 비교합니다.
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 yearMonth 형식 오류 / ST001 미래 달",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<MonthlyStatsResponse> getMonthly(
            Long memberId, @Parameter(description = "조회할 달", example = "2026-12", schema = @Schema(type = "string")) YearMonth yearMonth);

    @Operation(summary = "살까말까 통계", description = """
            그 달에 결정한 내 살까말까 기준으로 아낀 금액(참은 글: 살까 말까는 상품 가격, 뭐 살까는 가장 싼 상품 가격의 합),
            아낀 일수(아낀 금액 ÷ 그 달 하루 목표, 버림, 목표가 없으면 null), 참은/산 횟수, 참은 목록(아낀 금액 큰 순)을 조회합니다.
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 yearMonth 형식 오류 / ST001 미래 달",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<ShouldIBuyStatsResponse> getShouldIBuy(
            Long memberId, @Parameter(description = "조회할 달", example = "2026-12", schema = @Schema(type = "string")) YearMonth yearMonth);

    @Operation(summary = "카테고리 상세 통계", description = """
            그 달 카테고리 금액, 전체 지출 대비 비율, 지난달 같은 기간 대비 차이, 최근 6개월 추이(오래된 순)와 평균(버림),
            그 달 이 카테고리 내역(날짜 내림차순, 같은 날은 최신 등록순)을 조회합니다.
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 yearMonth 형식 오류 / ST001 미래 달",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "T003 존재하지 않거나 내 카테고리가 아님",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<CategoryStatsResponse> getCategory(
            Long memberId, @Parameter(description = "카테고리 id", example = "1") Long categoryId,
            @Parameter(description = "조회할 달", example = "2026-12", schema = @Schema(type = "string")) YearMonth yearMonth);
}
