package com.example.demo.controller.transaction;

import com.example.demo.dto.transaction.MonthlyTransactionsResponse;
import com.example.demo.dto.transaction.RecentTransactionResponse;
import com.example.demo.dto.transaction.TransactionBulkRequest;
import com.example.demo.dto.transaction.TransactionRequest;
import com.example.demo.dto.transaction.TransactionResponse;
import com.example.demo.dto.transaction.TransactionUpdateRequest;
import com.example.demo.global.exception.ErrorResponse;
import com.example.demo.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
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

    @Operation(summary = "내역 수정", description = """
            내역 전체 필드를 수정합니다. 날짜·금액·타입이 바뀌면 이전/새 날짜(달)의 합계가 함께 조정됩니다.

            **그룹에 공유 (groupIds)**
            - 생략(null): 공유 그룹은 그대로 둡니다.
            - 빈 배열 `[]`: 공유를 전부 해제합니다 (나만 보는 내역).
            - 값이 있으면 그 목록으로 바꿉니다.
              - 새로 추가된 그룹에는 이 내역을 담은 소비 공유 카드를 보냅니다 (POST /transactions/share 와 같음).
              - 빠진 그룹은 공유를 지우고, 그 그룹에 보낸 카드에서 이 내역을 뺍니다 (내역 삭제와 같은 방식: 이 내역만 빠지고, 남은 내역이 없으면 deleted 카드).
              - 그대로인 그룹에는 카드를 다시 보내지 않습니다.
            - 그룹은 모두 지금 내 그룹이어야 하고(아니면 G002), 지출만 공유할 수 있습니다(수입에 그룹이 있으면 G009).
            - 이미 나간 그룹의 공유는 응답에 보이지 않고 바뀌지 않습니다.

            응답의 sharedGroups 는 수정 후 공유된 그룹입니다 (지금 내가 속한 그룹만, 그룹 id 순).
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "수정 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 입력값 오류 / T006 타입-카테고리 불일치 / G009 수입 내역은 공유 불가",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "T002 다른 회원의 내역 / T004 다른 회원의 카테고리 / G002 내 그룹이 아님",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "T001 존재하지 않는 내역 / T003 존재하지 않는 카테고리",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<TransactionResponse> updateTransaction(Long memberId, Long transactionId, TransactionUpdateRequest request);

    @Operation(summary = "내역 삭제", description = "내역을 삭제하고 합계에서 뺍니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "삭제 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "T002 다른 회원의 내역",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "T001 존재하지 않는 내역",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<Void> deleteTransaction(Long memberId, Long transactionId);

    @Operation(summary = "월별 내역 조회", description = "가계부 홈에서 그 달 전체 내역과 지출·수입 합계를 조회합니다. 내역마다 sharedGroups(공유된 그룹 중 지금 내가 속한 그룹, 그룹 id 순)가 함께 옵니다. 비어 있으면 나만 보는 내역입니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 year/month 형식 오류",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<MonthlyTransactionsResponse> getMonthlyTransactions(
            Long memberId,
            @Parameter(description = "조회할 연도", example = "2026") int year,
            @Parameter(description = "조회할 월", example = "12") int month);

    @Operation(summary = "카테고리별 이전 소비내역", description = """
            내역 추가 화면에서 카테고리를 고르면 칩으로 보여 줄 이전 내역입니다.
            이 카테고리의 내 내역 중 (content, amount)가 같은 것은 하나로 합치고, 마지막으로 쓴 날짜(lastUsedDate)가 최근인 것부터
            최대 limit 개(1~14, 기본 14)를 줍니다. 같은 날짜면 나중에 등록한 것이 먼저입니다. 삭제한 내역은 빠집니다.
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공 (내역이 없으면 빈 배열)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 limit 범위 오류 / categoryId 누락",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "T004 다른 회원의 카테고리",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "T003 존재하지 않는 카테고리",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<List<RecentTransactionResponse>> getRecentTransactions(
            Long memberId,
            @Parameter(description = "카테고리 id", example = "1") Long categoryId,
            @Parameter(description = "최대 개수 (1~14)", example = "14") int limit);
}
