package com.example.demo.ask.entity;

/**
 * 작성자의 마감 결정: 샀어요 / 안 샀어요.
 * "뭐 살까" 에서 BUY 면 Ask.purchasedOption 에 산 선택지를 저장하고, NOT_BUY 는 "둘 다 사지 않았어요".
 */
public enum AskDecision {
    BUY,
    NOT_BUY
}
