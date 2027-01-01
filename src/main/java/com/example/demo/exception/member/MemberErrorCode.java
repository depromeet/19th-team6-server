package com.example.demo.exception.member;

import com.example.demo.global.exception.ErrorCode;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public enum MemberErrorCode implements ErrorCode {

    MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "M001", "존재하지 않는 회원입니다."),
    DUPLICATE_COMMUNITY_NICKNAME(HttpStatus.CONFLICT, "M002", "이미 사용 중인 닉네임이에요."),
    ONBOARDING_ALREADY_COMPLETED(HttpStatus.CONFLICT, "M003", "이미 온보딩을 완료한 회원입니다."),
    CANNOT_BLOCK_SELF(HttpStatus.BAD_REQUEST, "M004", "자기 자신은 차단할 수 없어요."),
    ;

    private final HttpStatus status;
    private final String code;
    private final String message;

    MemberErrorCode(HttpStatus status, String code, String message) {
        this.status = status;
        this.code = code;
        this.message = message;
    }
}
