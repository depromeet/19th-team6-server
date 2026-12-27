package com.example.demo.dto.member;

import io.swagger.v3.oas.annotations.media.Schema;

/** 탈퇴 화면 안내용 ("가계부 기록 N개, 살까말까 N개가 사라져요") */
public record WithdrawalSummaryResponse(
        @Schema(description = "가계부 기록 수 (삭제한 내역 제외)", example = "128")
        long transactionCount,
        @Schema(description = "내가 올린 살까말까 수 (삭제한 글 제외)", example = "5")
        long shouldIBuyCount
) {
}
