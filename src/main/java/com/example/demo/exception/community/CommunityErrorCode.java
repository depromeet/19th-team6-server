package com.example.demo.exception.community;

import com.example.demo.global.exception.ErrorCode;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public enum CommunityErrorCode implements ErrorCode {

    POST_NOT_FOUND(HttpStatus.NOT_FOUND, "P001", "존재하지 않는 글입니다."),
    NOT_POST_AUTHOR(HttpStatus.FORBIDDEN, "P002", "내가 쓴 글만 수정 · 삭제할 수 있어요."),
    COMMUNITY_NICKNAME_REQUIRED(HttpStatus.CONFLICT, "P003", "커뮤니티 닉네임을 먼저 설정해 주세요."),
    INVALID_CURSOR(HttpStatus.BAD_REQUEST, "P004", "잘못된 커서입니다."),
    ;

    private final HttpStatus status;
    private final String code;
    private final String message;

    CommunityErrorCode(HttpStatus status, String code, String message) {
        this.status = status;
        this.code = code;
        this.message = message;
    }
}
