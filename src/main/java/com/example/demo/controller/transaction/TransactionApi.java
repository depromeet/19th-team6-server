package com.example.demo.controller.transaction;

import com.example.demo.dto.transaction.MonthlyTransactionsResponse;
import com.example.demo.dto.transaction.TransactionBulkRequest;
import com.example.demo.dto.transaction.TransactionRequest;
import com.example.demo.dto.transaction.TransactionResponse;
import com.example.demo.global.exception.ErrorResponse;
import com.example.demo.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.YearMonth;
import java.util.List;

@Tag(name = "Transaction", description = "가계부 내역 API (내역 추가 / 수정 / 삭제, 월별 조회)")
public interface TransactionApi {

    @Operation(summary = "내역 등록", description = "지출/수입 내역 1건을 등록합니다. 일별·월별 합계가 함께 갱신됩니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "등록 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 입력값 오류 / T006 타입-카테고리 불일치",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "T004 다른 회원의 카테고리",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "T003 존재하지 않는 카테고리",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<TransactionResponse> createTransaction(Long memberId, TransactionRequest request);

    @Operation(summary = "내역 여러 건 등록", description = "내역 추가 화면에서 여러 건(최대 20건)을 한 번에 등록합니다. 하나라도 실패하면 전부 등록되지 않습니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "등록 성공 (요청 순서대로)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 입력값 오류 / T006 타입-카테고리 불일치",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "T004 다른 회원의 카테고리",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<List<TransactionResponse>> createTransactions(Long memberId, TransactionBulkRequest request);

    @Operation(summary = "즐겨찾기로 거래 내역 기록", description = "즐겨찾기 내용(타입·카테고리·내용·금액) 그대로 오늘(한국 시간) 날짜에 거래 내역 1건을 등록합니다. 일별·월별 합계가 함께 갱신됩니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "기록 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "T008 다른 회원의 즐겨찾기",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "T007 존재하지 않는 즐겨찾기",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<TransactionResponse> createTransactionFromFavorite(Long memberId, Long favoriteId);

    @Operation(summary = "내역 수정", description = "내역 전체 필드를 수정합니다. 날짜·금액·타입이 바뀌면 이전/새 날짜(달)의 합계가 함께 조정됩니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "수정 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 입력값 오류 / T006 타입-카테고리 불일치",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "T002 다른 회원의 내역 / T004 다른 회원의 카테고리",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "T001 존재하지 않는 내역 / T003 존재하지 않는 카테고리",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<TransactionResponse> updateTransaction(Long memberId, Long transactionId, TransactionRequest request);

    @Operation(summary = "내역 삭제", description = "내역을 삭제하고 합계에서 뺍니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "삭제 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "T002 다른 회원의 내역",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "T001 존재하지 않는 내역",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<Void> deleteTransaction(Long memberId, Long transactionId);

    @Operation(summary = "월별 내역 조회", description = "가계부 홈에서 그 달 전체 내역과 지출·수입 합계를 조회합니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 yearMonth 형식 오류",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<MonthlyTransactionsResponse> getMonthlyTransactions(
            Long memberId,
            @Parameter(description = "조회할 달", example = "2026-12", schema = @Schema(type = "string")) YearMonth yearMonth);
}
