package com.example.demo.entity.shouldibuy;

/**
 * 작성자의 마감 결정: 샀어요 / 안 샀어요.
 * "뭐 살까" 에서 BUY 면 ShouldIBuyPost.purchasedProduct 에 산 선택지를 저장하고, NOT_BUY 는 "둘 다 사지 않았어요".
 */
public enum ShouldIBuyDecision {
    BUY,
    NOT_BUY
}
