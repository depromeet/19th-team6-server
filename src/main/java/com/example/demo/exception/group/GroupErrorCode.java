package com.example.demo.exception.group;

import com.example.demo.global.exception.ErrorCode;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public enum GroupErrorCode implements ErrorCode {

    GROUP_NOT_FOUND(HttpStatus.NOT_FOUND, "G001", "존재하지 않는 그룹입니다."),
    NOT_GROUP_MEMBER(HttpStatus.FORBIDDEN, "G002", "그룹 멤버만 이용할 수 있어요."),
    INVITE_CODE_NOT_FOUND(HttpStatus.NOT_FOUND, "G003", "없는 초대코드예요"),
    ALREADY_GROUP_MEMBER(HttpStatus.CONFLICT, "G004", "이미 참여 중인 그룹이에요."),
    ;

    private final HttpStatus status;
    private final String code;
    private final String message;

    GroupErrorCode(HttpStatus status, String code, String message) {
        this.status = status;
        this.code = code;
        this.message = message;
    }
}
