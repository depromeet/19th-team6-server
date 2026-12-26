package com.example.demo.repository.community;

/** 커뮤니티 글별 개수 집계 결과 */
public record CommunityPostCount(Long postId, long count) {
}
