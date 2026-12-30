package com.example.demo.repository.transaction;

/** 내역이 공유된 그룹 한 줄 (내역 목록에서 한 번에 읽기 위함) */
public record SharedGroupRow(Long transactionId, Long groupId, String name, String thumbnailUrl) {
}
