package com.example.demo.controller.community;

import com.example.demo.dto.community.CommunityPostDetailResponse;
import com.example.demo.dto.community.CommunityPostRequest;
import com.example.demo.global.exception.ErrorResponse;
import com.example.demo.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "CommunityPost", description = "커뮤니티 게시글 API (작성 / 조회 / 수정 / 삭제 / 북마크)")
public interface CommunityPostApi {

    @Operation(summary = "글 작성", description = """
            제목 1~40자, 내용 1~1000자, 사진 0~3장(사진 업로드 API 로 받은 imageUrl, purpose=COMMUNITY).
            커뮤니티 닉네임이 없으면 409(P003) 이고, 앱은 닉네임 설정 화면으로 보냅니다.
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "작성 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 입력값 오류",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "P003 커뮤니티 닉네임 없음",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<CommunityPostDetailResponse> createPost(Long memberId, CommunityPostRequest request);

    @Operation(summary = "글 상세")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "P001 없거나 삭제된 글",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<CommunityPostDetailResponse> getPost(Long memberId, Long postId);

    @Operation(summary = "글 수정", description = "작성자만. 수정 후의 전체 값을 보냅니다 (사진은 통째로 교체, 생략하면 사진 없음).")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "수정 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 입력값 오류",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "P002 작성자 아님",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "P001 없거나 삭제된 글",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<CommunityPostDetailResponse> updatePost(Long memberId, Long postId, CommunityPostRequest request);

    @Operation(summary = "글 삭제", description = "작성자만. 피드 · 검색 · 북마크 목록에서 빠집니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "삭제 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "P002 작성자 아님",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "P001 없거나 삭제된 글",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<Void> deletePost(Long memberId, Long postId);

    @Operation(summary = "북마크", description = "이미 북마크했으면 그대로입니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "북마크 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "P001 없거나 삭제된 글",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<Void> bookmark(Long memberId, Long postId);

    @Operation(summary = "북마크 해제", description = "북마크하지 않았거나 글이 삭제됐어도 성공입니다.")
    ApiResponse<Void> unbookmark(Long memberId, Long postId);
}
