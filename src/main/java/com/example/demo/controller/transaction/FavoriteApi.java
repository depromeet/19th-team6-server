package com.example.demo.controller.transaction;

import com.example.demo.dto.transaction.FavoriteCreateRequest;
import com.example.demo.dto.transaction.FavoriteListResponse;
import com.example.demo.dto.transaction.FavoriteResponse;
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

    @Operation(summary = "즐겨찾기 수정", description = """
            즐겨찾기 추가와 같은 필드 · 같은 검증으로 전체 수정합니다. 순서(목록 위치)는 그대로입니다.
            기존 내역 내용으로 바꾸려면 transactionId 만, 직접 바꾸려면 categoryId · content · amount 를 보냅니다.
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "수정 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 입력값 오류",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "T008 다른 회원의 즐겨찾기 / T002 다른 회원의 내역 / T004 다른 회원의 카테고리",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "T007 존재하지 않는 즐겨찾기 / T001 존재하지 않는 내역 / T003 존재하지 않는 카테고리",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<FavoriteResponse> updateFavorite(Long memberId, Long favoriteId, FavoriteCreateRequest request);

    @Operation(summary = "즐겨찾기 삭제")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "삭제 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "T008 다른 회원의 즐겨찾기",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "T007 존재하지 않는 즐겨찾기",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<Void> deleteFavorite(Long memberId, Long favoriteId);
}
