package com.example.demo.dto.shouldibuy;

import com.example.demo.entity.shouldibuy.CommentVisibility;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 살까말까 댓글. isPrivate 이면(공개범위 때문에 볼 수 없으면) 작성자 · 그룹 · 투표 · 내용 · 사진을 비우고
 * isPostAuthor · voteChanged 도 false 로 둔다 (누가 썼는지 드러나지 않게).
 * 작성자가 탈퇴한 댓글(답글이 남아 있을 때만 남는다)은 deleted 자리표시로, 작성자는 "탈퇴한 뭉치" 이고
 * 그룹 · 투표 · 내용 · 사진을 비운다.
 * 커뮤니티에서 볼 때 내가 차단한 사람의 댓글(보이는 답글이 있을 때만 남는다)은 blocked 자리표시로, 작성자 · 그룹 · 투표 · 내용 · 사진을 비운다.
 * 가려지거나 자리표시인 댓글은 mention 도 null 이다.
 */
public record CommentResponse(
        @Schema(description = "댓글 id", example = "100")
        Long id,
        @Schema(description = "작성자 (isPrivate · blocked 이면 null)", nullable = true)
        ShouldIBuyAuthorResponse author,
        @Schema(description = "답글에 단 답글이면 답한 사람 (\"@닉네임\", 작성자와 같은 닉네임 규칙). 없거나 커뮤니티로 볼 때 내가 차단한 사람이면 null",
                nullable = true)
        CommentMentionResponse mention,
        @Schema(description = "글 작성자가 쓴 댓글인지 (isPrivate 이면 false)", example = "false")
        boolean isPostAuthor,
        @Schema(description = "내가 쓴 댓글인지", example = "true")
        boolean isMine,
        @Schema(description = "글이 올라온 그룹 중 댓글 작성자가 속한 그룹 (글 작성자가 아니면 내가 속한 그룹으로 한 번 더 좁힘, isPrivate 이면 빈 목록)")
        List<ShouldIBuyGroupResponse> groups,
        @Schema(description = "작성 당시 댓글 작성자의 투표 (isPrivate 이거나 투표 전이면 null)", nullable = true)
        MyVoteResponse votedChoice,
        @Schema(description = "작성 당시 투표가 있었고 지금 투표와 다르면 true (바꿨거나 취소함)", example = "false")
        boolean voteChanged,
        @Schema(description = "공개범위", example = "ALL")
        CommentVisibility visibility,
        @Schema(description = "공개범위 때문에 가려졌는지", example = "false")
        boolean isPrivate,
        @Schema(description = "작성자가 탈퇴한 댓글 자리표시인지 (답글이 있을 때만 남음, 작성자 \"탈퇴한 뭉치\", 내용 · 사진 비움)",
                example = "false")
        boolean deleted,
        @Schema(description = "커뮤니티에서 볼 때 내가 차단한 사람의 댓글 자리표시인지 (\"차단한 유저의 댓글이에요\", 답글이 있을 때만 남음, 작성자 null)",
                example = "false")
        boolean blocked,
        @Schema(description = "내용 (isPrivate · deleted · blocked 이거나 사진만 있으면 null)", nullable = true)
        String content,
        @Schema(description = "사진 (isPrivate · deleted · blocked 이면 빈 목록)")
        List<String> imageUrls,
        @Schema(description = "작성 시각 (한국 시간)")
        LocalDateTime createdAt,
        @Schema(description = "답글 (오래된 순, 답글의 replies 는 빈 목록)")
        List<CommentResponse> replies
) {
}
