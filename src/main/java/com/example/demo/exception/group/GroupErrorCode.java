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
    BUDGET_NOT_SET(HttpStatus.BAD_REQUEST, "G005", "이 달 목표를 먼저 설정해 주세요."),
    INVALID_CURSOR(HttpStatus.BAD_REQUEST, "G006", "beforeId 와 afterId 는 함께 쓸 수 없어요."),
    INVALID_PAGE_SIZE(HttpStatus.BAD_REQUEST, "G007", "size 는 1 ~ 100 사이여야 해요."),
    MESSAGE_NOT_IN_GROUP(HttpStatus.BAD_REQUEST, "G008", "이 채팅방의 메시지가 아니에요."),
    ONLY_EXPENSE_SHAREABLE(HttpStatus.BAD_REQUEST, "G009", "지출 내역만 공유할 수 있어요."),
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
