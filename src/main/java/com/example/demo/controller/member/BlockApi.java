package com.example.demo.controller.member;

import com.example.demo.dto.member.BlockRequest;
import com.example.demo.dto.member.BlockedMemberResponse;
import com.example.demo.global.exception.ErrorResponse;
import com.example.demo.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;

@Tag(name = "Block", description = """
        커뮤니티 사용자 차단 API. 차단한 사람의 커뮤니티 글 · 댓글(커뮤니티 공개 살까말까 포함)이 나에게만 안 보이고, 상대에게는 알리지 않습니다.
        피드 · 검색 · 북마크 · 내가 댓글 단 글에서 빠지고 상세는 404 입니다. 답글이 달린 차단한 사람의 댓글은 blocked=true 자리표시
        ("차단한 유저의 댓글이에요")로 남고, 답글이 없거나 답글인 경우 목록에서 빠지며 댓글 수에서도 빠집니다.
        그룹(살까말까 그룹 공유 · 댓글 · 채팅)에는 영향이 없습니다.""")
public interface BlockApi {

    @Operation(summary = "차단", description = "이미 차단한 사람이면 그대로 200 입니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "차단 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 입력값 오류 / M004 자기 자신",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "M001 없거나 탈퇴한 회원",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<Void> block(Long memberId, BlockRequest request);

    @Operation(summary = "차단 해제", description = "경로의 blockedMemberId 는 차단한 회원 id 입니다. 차단하지 않은 사람이어도 200 이고, 해제하면 다시 보입니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "해제 성공")
    })
    ApiResponse<Void> unblock(Long memberId, Long blockedMemberId);

    @Operation(summary = "차단 목록", description = "내가 차단한 사람, 최근 차단 순.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공")
    })
    ApiResponse<List<BlockedMemberResponse>> getBlocks(Long memberId);
}
