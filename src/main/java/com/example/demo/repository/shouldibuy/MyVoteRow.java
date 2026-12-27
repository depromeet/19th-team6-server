package com.example.demo.repository.shouldibuy;

import com.example.demo.entity.shouldibuy.VoteType;

/** 회원이 한 투표 한 건. BUY_OR_NOT 은 voteType, CHOICE 는 productId 가 있다. */
public record MyVoteRow(Long postId, VoteType voteType, Long productId) {
}
