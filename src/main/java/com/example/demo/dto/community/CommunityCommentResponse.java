package com.example.demo.dto.community;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 커뮤니티 댓글. 답글이 남아 있는 삭제된 댓글(isDeleted), 신고로 숨겨진 댓글(isHidden), 내가 차단한 사람의 댓글(blocked)은 자리표시로만 내려가고
 * 작성자 · 멘션 · 내용 · 사진을 비운다 (isPostAuthor · isMine 도 false).
 */
public record CommunityCommentResponse(
        @Schema(description = "댓글 id", example = "100")
        Long id,
        @Schema(description = "작성자 (자리표시면 null)", nullable = true)
        CommunityAuthorResponse author,
        @Schema(description = "답글에 단 답글이면 답한 사람 (\"@커뮤니티 닉네임\"). 없거나 내가 차단한 사람이면 null",
                nullable = true)
        CommunityCommentMentionResponse mention,
        @Schema(description = "글 작성자가 쓴 댓글인지", example = "false")
        boolean isPostAuthor,
        @Schema(description = "내가 쓴 댓글인지", example = "true")
        boolean isMine,
        @Schema(description = "삭제된 댓글 자리표시인지 (\"삭제된 댓글입니다\")", example = "false")
        boolean isDeleted,
        @Schema(description = "신고로 숨겨진 댓글 자리표시인지", example = "false")
        boolean isHidden,
        @Schema(description = "내가 차단한 사람의 댓글 자리표시인지 (\"차단한 유저의 댓글이에요\", 답글이 있을 때만 남음)",
                example = "false")
        boolean blocked,
        @Schema(description = "내용 (자리표시거나 사진만 있으면 null)", nullable = true)
        String content,
        @Schema(description = "사진 (자리표시면 빈 목록)")
        List<String> imageUrls,
        @Schema(description = "작성 시각 (한국 시간, 삭제된 댓글 자리표시면 null)", nullable = true)
        LocalDateTime createdAt,
        @Schema(description = "답글 (오래된 순, 답글의 replies 는 빈 목록)")
        List<CommunityCommentResponse> replies
) {

    public static CommunityCommentResponse deleted(Long id, List<CommunityCommentResponse> replies) {
        return new CommunityCommentResponse(id, null, null, false, false, true, false, false, null, List.of(), null,
                replies);
    }

    public static CommunityCommentResponse hidden(Long id, LocalDateTime createdAt,
                                                  List<CommunityCommentResponse> replies) {
        return new CommunityCommentResponse(id, null, null, false, false, false, true, false, null, List.of(),
                createdAt, replies);
    }

    public static CommunityCommentResponse blocked(Long id, LocalDateTime createdAt,
                                                   List<CommunityCommentResponse> replies) {
        return new CommunityCommentResponse(id, null, null, false, false, false, false, true, null, List.of(),
                createdAt, replies);
    }
}
