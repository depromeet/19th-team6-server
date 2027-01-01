package com.example.demo.controller.community;

import com.example.demo.dto.community.CommunityCommentCreateRequest;
import com.example.demo.dto.community.CommunityCommentListResponse;
import com.example.demo.dto.community.CommunityCommentResponse;
import com.example.demo.global.exception.ErrorResponse;
import com.example.demo.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "CommunityComment", description = "커뮤니티 댓글 API. 글이 없거나 삭제됐거나, 신고로 숨겨진 남의 글이면 404(P001).")
public interface CommunityCommentApi {

    @Operation(summary = "댓글 목록", description = """
            오래된 순이고 답글은 부모의 replies 안에 있습니다 (1단계).
            답글이 남아 있는 삭제된 댓글은 isDeleted=true("삭제된 댓글입니다"), 신고로 숨겨진 댓글은 isHidden=true 자리표시로 내려갑니다.
            답글이 없으면 자리표시 없이 빠집니다. 신고로 숨겨진 댓글도 작성자 본인에게는 그대로 보입니다.
            내가 차단한 사람의 댓글은 답글이 있으면 blocked=true 자리표시("차단한 유저의 댓글이에요"), 없으면 빠지고, 답글이면 빠집니다 (commentCount 에서도 제외).
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "P001 없거나 볼 수 없는 글",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<CommunityCommentListResponse> getComments(Long memberId, Long postId);

    @Operation(summary = "댓글 · 답글 작성", description = "내용 0~300자 + 사진 0~3장 (둘 다 비면 400). 답글은 parentId. 답글에 답글을 달면 최상위 댓글 아래(1단계)에 저장하고 mention 으로 답한 사람을 보여 준다 (다른 글 · 삭제된 댓글 · 부모가 삭제된 답글은 400). 커뮤니티 닉네임이 없으면 409.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "작성 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 입력값 오류 · 빈 댓글 / P006 잘못된 부모 댓글",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "P001 없거나 볼 수 없는 글",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "P003 커뮤니티 닉네임 없음",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<CommunityCommentResponse> createComment(Long memberId, Long postId,
                                                        CommunityCommentCreateRequest request);

    @Operation(summary = "댓글 삭제", description = "작성자만. 답글이 남아 있으면 \"삭제된 댓글입니다\"로 보입니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "삭제 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "P007 작성자 아님",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "P005 없거나 삭제된 댓글",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<Void> deleteComment(Long memberId, Long postId, Long commentId);
}
