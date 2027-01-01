package com.example.demo.exception.terms;

import com.example.demo.global.exception.ErrorCode;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public enum TermsErrorCode implements ErrorCode {

    TERMS_NOT_FOUND(HttpStatus.NOT_FOUND, "TM001", "존재하지 않는 약관입니다."),
    ;

    private final HttpStatus status;
    private final String code;
    private final String message;

    TermsErrorCode(HttpStatus status, String code, String message) {
        this.status = status;
        this.code = code;
        this.message = message;
    }
}
