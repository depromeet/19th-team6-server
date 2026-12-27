package com.example.demo.repository.transaction;

import java.time.LocalDate;

/** 날짜별 금액 합계 (통계 카테고리 상세 조회용 projection) */
public record DateAmountSum(LocalDate date, Long amount) {
}
