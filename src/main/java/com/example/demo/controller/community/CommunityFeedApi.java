package com.example.demo.controller.community;

import com.example.demo.dto.community.CommunityFeedResponse;
import com.example.demo.dto.community.CommunityFeedTab;
import com.example.demo.dto.community.CommunityPostListResponse;
import com.example.demo.global.exception.ErrorResponse;
import com.example.demo.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "CommunityFeed", description = """
        커뮤니티 피드 / 검색 / 내 커뮤니티. 모두 커서 페이지네이션입니다:
        첫 페이지는 cursor 없이, 다음 페이지는 응답의 nextCursor 를 그대로 보냅니다 (hasNext=false 면 끝). size 1~50, 기본 20.
        """)
public interface CommunityFeedApi {

    @Operation(summary = "피드", description = """
            일반 글과 커뮤니티에 공개된 살까말까를 최신순으로 섞어 줍니다. 신고가 5건 이상 쌓인 남의 글은 빠집니다. 항목마다 type(POST | SHOULD_I_BUY)에 맞는 쪽이 채워집니다.
            tab: ALL(전체) / SHOULD_I_BUY(살까 말까) / WHAT_TO_BUY(뭐 살까) / SAVING_TIP · LEDGER_PROOF · LIVING_ALONE · QUESTION · FREE(일반 글 주제)
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 잘못된 tab · size / P004 잘못된 커서",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<CommunityFeedResponse> getFeed(
            Long memberId,
            @Parameter(description = "탭 (기본 ALL)", example = "ALL") CommunityFeedTab tab,
            @Parameter(description = "다음 페이지 커서 (첫 페이지는 생략)") String cursor,
            @Parameter(description = "페이지 크기 (1~50, 기본 20)", example = "20") int size);

    @Operation(summary = "검색", description = "제목 · 내용에 검색어가 들어간 일반 글 (최신순). 검색어는 앞뒤 공백 빼고 2자 이상. 최근 검색어는 앱에서 저장합니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 검색어 2자 미만 · 잘못된 size / P004 잘못된 커서",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<CommunityPostListResponse> search(
            Long memberId,
            @Parameter(description = "검색어 (2자 이상)", example = "장보기") String q,
            @Parameter(description = "다음 페이지 커서 (첫 페이지는 생략)") String cursor,
            @Parameter(description = "페이지 크기 (1~50, 기본 20)", example = "20") int size);

    @Operation(summary = "내가 쓴 글", description = "내 일반 글 (최신순)")
    ApiResponse<CommunityPostListResponse> getMyPosts(
            Long memberId,
            @Parameter(description = "다음 페이지 커서 (첫 페이지는 생략)") String cursor,
            @Parameter(description = "페이지 크기 (1~50, 기본 20)", example = "20") int size);

    @Operation(summary = "내 북마크", description = "북마크한 글 (북마크한 순, 최신순). 삭제된 글, 신고로 숨겨진 남의 글은 빠집니다.")
    ApiResponse<CommunityPostListResponse> getMyBookmarks(
            Long memberId,
            @Parameter(description = "다음 페이지 커서 (첫 페이지는 생략)") String cursor,
            @Parameter(description = "페이지 크기 (1~50, 기본 20)", example = "20") int size);

    @Operation(summary = "댓글 단 글", description = "내가 댓글 단 일반 글 (내가 마지막으로 댓글 단 시각 최신순). 삭제한 댓글만 있는 글, 삭제된 글, 신고로 숨겨진 남의 글은 빠집니다.")
    ApiResponse<CommunityPostListResponse> getMyCommentedPosts(
            Long memberId,
            @Parameter(description = "다음 페이지 커서 (첫 페이지는 생략)") String cursor,
            @Parameter(description = "페이지 크기 (1~50, 기본 20)", example = "20") int size);
}
