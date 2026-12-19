package com.example.demo.entity.shouldibuy;

/**
 * 작성자의 마감 결정: 샀어요 / 안 샀어요.
 * BUY 면 두 유형 모두 ShouldIBuyPost.purchasedProduct 에 산 상품을 저장하고, NOT_BUY 는 "사지 않았어요".
 */
public enum ShouldIBuyDecision {
    BUY,
    NOT_BUY
}
