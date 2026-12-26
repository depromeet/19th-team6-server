package com.example.demo.exception.report;

import com.example.demo.global.exception.ErrorCode;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public enum ReportErrorCode implements ErrorCode {

    REPORT_TARGET_NOT_FOUND(HttpStatus.NOT_FOUND, "R001", "신고할 글이나 댓글을 찾을 수 없어요."),
    CANNOT_REPORT_OWN(HttpStatus.BAD_REQUEST, "R002", "내가 쓴 글이나 댓글은 신고할 수 없어요."),
    ALREADY_REPORTED(HttpStatus.CONFLICT, "R003", "이미 신고했어요."),
    ;

    private final HttpStatus status;
    private final String code;
    private final String message;

    ReportErrorCode(HttpStatus status, String code, String message) {
        this.status = status;
        this.code = code;
        this.message = message;
    }
}
