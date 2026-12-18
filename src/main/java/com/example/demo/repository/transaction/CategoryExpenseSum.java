package com.example.demo.repository.transaction;

/** 카테고리별 지출 합계 (월말결산 조회용 projection) */
public record CategoryExpenseSum(Long categoryId, String categoryName, String categoryIconKey, Long amount) {
}
