package com.example.demo.controller.transaction;

import com.example.demo.dto.transaction.CategoryCreateRequest;
import com.example.demo.dto.transaction.CategoryListResponse;
import com.example.demo.dto.transaction.CategoryResponse;
import com.example.demo.dto.transaction.CategoryUpdateRequest;
import com.example.demo.global.exception.ErrorResponse;
import com.example.demo.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Category", description = "가계부 카테고리 API (마이 > 카테고리 관리)")
public interface CategoryApi {

    @Operation(summary = "카테고리 목록", description = "기본 카테고리 + 내가 추가한 카테고리를 지출/수입으로 나눠 반환합니다. '기타'는 항상 마지막입니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "A004 인증 필요",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<CategoryListResponse> getCategories(Long memberId);

    @Operation(summary = "카테고리 추가", description = "지출 또는 수입 카테고리를 추가합니다. 같은 타입의 마지막('기타' 앞)에 놓입니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "추가 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 입력값 오류",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<CategoryResponse> createCategory(Long memberId, CategoryCreateRequest request);

    @Operation(summary = "카테고리 수정", description = "내가 추가한 카테고리의 이름/아이콘을 수정합니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "수정 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 입력값 오류 / T005 기본 카테고리",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "T004 다른 회원의 카테고리",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "T003 존재하지 않는 카테고리",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<CategoryResponse> updateCategory(Long memberId, Long categoryId, CategoryUpdateRequest request);

    @Operation(summary = "카테고리 삭제", description = "내가 추가한 카테고리를 삭제합니다. 그 카테고리의 내역과 즐겨찾기는 같은 타입의 '기타'로 옮겨집니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "삭제 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "T005 기본 카테고리",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "T004 다른 회원의 카테고리",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "T003 존재하지 않는 카테고리",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<Void> deleteCategory(Long memberId, Long categoryId);
}
