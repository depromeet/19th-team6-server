package com.example.demo.controller.shouldibuy;

import com.example.demo.dto.shouldibuy.CommentCreateRequest;
import com.example.demo.dto.shouldibuy.CommentListResponse;
import com.example.demo.dto.shouldibuy.CommentResponse;
import com.example.demo.global.exception.ErrorResponse;
import com.example.demo.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "ShouldIBuyComment", description = "살까말까 댓글 · 답글 API. 글의 작성자와 글이 올라온 그룹의 현재 멤버만 이용할 수 있습니다.")
public interface ShouldIBuyCommentApi {

    @Operation(summary = "댓글 목록", description = """
            오래된 순이고, 답글은 부모 댓글의 replies 안에 있습니다.
            MEMBERS_ONLY 댓글을 볼 수 없는 사람에게는 isPrivate=true 로 작성자 · 그룹 · 투표 · 내용 · 사진을 비우고, 그 답글도 똑같이 가립니다.
            commentCount 는 답글 포함, 삭제 제외, 가려진 댓글 포함입니다.
            커뮤니티 사용자로 볼 때 내가 차단한 사람의 댓글은 답글이 있으면 blocked=true 자리표시, 없으면 빠지고 commentCount 에서도 빠집니다 (그룹 멤버로 볼 때는 그대로).
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "S002 접근 권한 없음",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "S001 존재하지 않는 살까말까",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<CommentListResponse> getComments(Long memberId, Long shouldIBuyId);

    @Operation(summary = "댓글 / 답글 작성", description = """
            글(500자)과 사진(최대 3장, http(s)) 중 하나는 필수입니다. 마감된 글에도 쓸 수 있습니다.
            parentId 를 주면 답글이며, 답글에 답글을 달면 최상위 댓글 아래(1단계)에 저장하고 mention 으로 답한 사람을 보여 줍니다. 다른 글의 댓글, 탈퇴 자리표시, 부모가 삭제된 답글에는 달 수 없습니다(400).
            작성할 때 내 현재 투표가 함께 저장됩니다.
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "작성 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 입력값 오류 / S014 답글 제한",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "S002 접근 권한 없음",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "S001 존재하지 않는 살까말까",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<CommentResponse> createComment(Long memberId, Long shouldIBuyId, CommentCreateRequest request);

    @Operation(summary = "댓글 삭제", description = "내가 쓴 댓글만 삭제할 수 있습니다. 부모 댓글을 지우면 답글도 함께 숨겨집니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "삭제 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "S015 내 댓글이 아님",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "S013 존재하지 않는 댓글",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<Void> deleteComment(Long memberId, Long shouldIBuyId, Long commentId);
}
