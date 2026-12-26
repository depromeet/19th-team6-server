package com.example.demo.repository.community;

import java.time.LocalDateTime;

/** 내가 댓글 단 글과 내가 그 글에 마지막으로 댓글 단 시각 */
public record CommentedPostRow(Long postId, LocalDateTime lastCommentedAt) {
}
