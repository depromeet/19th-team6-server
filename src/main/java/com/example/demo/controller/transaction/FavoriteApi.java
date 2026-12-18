package com.example.demo.controller.transaction;

import com.example.demo.dto.transaction.FavoriteCreateRequest;
import com.example.demo.dto.transaction.FavoriteListResponse;
import com.example.demo.dto.transaction.FavoriteResponse;
import com.example.demo.dto.transaction.TransactionResponse;
import com.example.demo.global.exception.ErrorResponse;
import com.example.demo.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Favorite", description = "자주 쓰는 내역 즐겨찾기 API (최대 14개)")
public interface FavoriteApi {

    @Operation(summary = "즐겨찾기 목록")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공")
    })
    ApiResponse<FavoriteListResponse> getFavorites(Long memberId);

    @Operation(summary = "즐겨찾기 추가", description = """
            기존 내역에서 추가하려면 transactionId 만, 직접 추가하려면 categoryId · content · amount 를 보냅니다.
            최대 14개까지 추가할 수 있습니다.
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "추가 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 입력값 오류 / T009 14개 초과",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "T002 다른 회원의 내역 / T004 다른 회원의 카테고리",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "T001 존재하지 않는 내역 / T003 존재하지 않는 카테고리",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<FavoriteResponse> addFavorite(Long memberId, FavoriteCreateRequest request);

    @Operation(summary = "즐겨찾기 삭제")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "삭제 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "T008 다른 회원의 즐겨찾기",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "T007 존재하지 않는 즐겨찾기",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<Void> deleteFavorite(Long memberId, Long favoriteId);

    @Operation(summary = "즐겨찾기로 바로 기록", description = "즐겨찾기 내용 그대로 오늘(한국 시간) 날짜에 내역을 등록합니다. 합계도 함께 갱신됩니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "기록 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "T008 다른 회원의 즐겨찾기",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "T007 존재하지 않는 즐겨찾기",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<TransactionResponse> recordFavorite(Long memberId, Long favoriteId);
}
