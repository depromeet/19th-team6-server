package com.example.demo.repository.transaction;

import java.time.LocalDate;

/** 이전 소비내역: (내용, 금액) 별로 합친 한 줄과 마지막으로 쓴 날짜 · 그 내역의 id (projection) */
public record RecentTransactionRow(Long id, String content, Integer amount, LocalDate lastUsedDate) {
}
