package com.example.demo.controller.transaction;

import com.example.demo.dto.transaction.BudgetAmountResponse;
import com.example.demo.dto.transaction.BudgetResponse;
import com.example.demo.dto.transaction.BudgetUpdateRequest;
import com.example.demo.dto.transaction.MonthlyLedgerResponse;
import com.example.demo.dto.transaction.MonthlyRecapResponse;
import com.example.demo.global.exception.ErrorResponse;
import com.example.demo.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.YearMonth;

@Tag(name = "Ledger", description = "가계부 홈 API (월 요약 · 달력, 이달 목표, 월말결산)")
public interface LedgerApi {

    @Operation(summary = "월별 가계부 (홈 · 달력)", description = """
            월 예산, 하루 목표(월 예산 ÷ 그 달 일수, 1원 미만 버림), 남은 예산, 월 총지출/총수입과
            기록이 있는 날짜별 지출·수입 합계 + 목표 달성 여부를 조회합니다.
            아직 기록이 없는 달은 직전 달 목표를 이어받은 값으로 보여줍니다.
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 yearMonth 형식 오류",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<MonthlyLedgerResponse> getMonthly(
            Long memberId, @Parameter(description = "조회할 달", example = "2026-12", schema = @Schema(type = "string")) YearMonth yearMonth);

    @Operation(summary = "이달 목표 조회", description = """
            그 달 목표 금액을 조회합니다. 지난 달 · 이번 달 · 미래 달 모두 조회할 수 있습니다.
            그 달 목표를 따로 정하지 않았으면 직전 달 목표를 이어받은 값을, 목표를 정한 적이 없으면 budgetAmount null 을 줍니다.
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 yearMonth 형식 오류",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<BudgetAmountResponse> getBudget(
            Long memberId, @Parameter(description = "조회할 달", example = "2026-12", schema = @Schema(type = "string")) YearMonth yearMonth);

    @Operation(summary = "이달 목표 설정/변경", description = "이번 달 또는 미래 달의 목표를 설정합니다. 지난 달은 변경할 수 없습니다. 하루 목표·달성 여부는 그 달 지난 날짜까지 바로 반영됩니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "설정 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 입력값 오류 / T010 지난 달",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<BudgetResponse> updateBudget(Long memberId, BudgetUpdateRequest request);

    @Operation(summary = "월말결산", description = "한 달 총지출, 목표 대비 차액/사용률, 목표 달성 일수, 카테고리별 지출 합계 상위 5개를 조회합니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 yearMonth 형식 오류",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<MonthlyRecapResponse> getMonthlyRecap(
            Long memberId, @Parameter(description = "결산할 달", example = "2026-12", schema = @Schema(type = "string")) YearMonth yearMonth);
}
