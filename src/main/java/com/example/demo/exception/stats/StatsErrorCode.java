package com.example.demo.exception.stats;

import com.example.demo.global.exception.ErrorCode;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public enum StatsErrorCode implements ErrorCode {

    FUTURE_MONTH_NOT_ALLOWED(HttpStatus.BAD_REQUEST, "ST001", "아직 오지 않은 달의 통계는 볼 수 없어요."),
    ;

    private final HttpStatus status;
    private final String code;
    private final String message;

    StatsErrorCode(HttpStatus status, String code, String message) {
        this.status = status;
        this.code = code;
        this.message = message;
    }
}
