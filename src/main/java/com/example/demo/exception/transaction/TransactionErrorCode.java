package com.example.demo.exception.transaction;

import com.example.demo.global.exception.ErrorCode;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public enum TransactionErrorCode implements ErrorCode {

    TRANSACTION_NOT_FOUND(HttpStatus.NOT_FOUND, "T001", "존재하지 않는 내역입니다."),
    TRANSACTION_ACCESS_DENIED(HttpStatus.FORBIDDEN, "T002", "다른 회원의 내역에는 접근할 수 없습니다."),
    CATEGORY_NOT_FOUND(HttpStatus.NOT_FOUND, "T003", "존재하지 않는 카테고리입니다."),
    CATEGORY_ACCESS_DENIED(HttpStatus.FORBIDDEN, "T004", "다른 회원의 카테고리에는 접근할 수 없습니다."),
    DEFAULT_CATEGORY_NOT_MODIFIABLE(HttpStatus.BAD_REQUEST, "T005", "기본 카테고리는 수정하거나 삭제할 수 없어요."),
    CATEGORY_TYPE_MISMATCH(HttpStatus.BAD_REQUEST, "T006", "내역 타입과 카테고리 타입이 일치하지 않습니다."),
    FAVORITE_NOT_FOUND(HttpStatus.NOT_FOUND, "T007", "존재하지 않는 즐겨찾기입니다."),
    FAVORITE_ACCESS_DENIED(HttpStatus.FORBIDDEN, "T008", "다른 회원의 즐겨찾기에는 접근할 수 없습니다."),
    FAVORITE_LIMIT_EXCEEDED(HttpStatus.BAD_REQUEST, "T009", "즐겨찾기는 최대 14개까지 추가할 수 있어요."),
    PAST_MONTH_BUDGET_NOT_MODIFIABLE(HttpStatus.BAD_REQUEST, "T010", "지난 달 목표는 변경할 수 없어요."),
    ;

    private final HttpStatus status;
    private final String code;
    private final String message;

    TransactionErrorCode(HttpStatus status, String code, String message) {
        this.status = status;
        this.code = code;
        this.message = message;
    }
}
