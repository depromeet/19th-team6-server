package com.example.demo.exception.shouldibuy;

import com.example.demo.global.exception.ErrorCode;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public enum ShouldIBuyErrorCode implements ErrorCode {

    SHOULD_I_BUY_NOT_FOUND(HttpStatus.NOT_FOUND, "S001", "존재하지 않는 살까말까입니다."),
    SHOULD_I_BUY_ACCESS_DENIED(HttpStatus.FORBIDDEN, "S002", "살까말까가 올라온 그룹의 멤버만 볼 수 있어요."),
    NOT_AUTHOR(HttpStatus.FORBIDDEN, "S003", "작성자만 할 수 있어요."),
    AUTHOR_CANNOT_VOTE(HttpStatus.FORBIDDEN, "S004", "내가 올린 살까말까에는 투표할 수 없어요."),
    VOTE_CLOSED(HttpStatus.CONFLICT, "S005", "마감된 살까말까에는 투표할 수 없어요."),
    ALREADY_DECIDED(HttpStatus.CONFLICT, "S006", "이미 결정한 살까말까예요."),
    LOCKED_AFTER_VOTE(HttpStatus.CONFLICT, "S007", "투표가 시작돼서 제목, 내용, 링크만 바꿀 수 있어요."),
    INVALID_PRODUCT(HttpStatus.BAD_REQUEST, "S008", "이 살까말까의 상품이 아니에요."),
    VOTE_TYPE_MISMATCH(HttpStatus.BAD_REQUEST, "S009", "살까말까 유형에 맞지 않는 투표예요."),
    NOT_MY_GROUP(HttpStatus.FORBIDDEN, "S010", "내가 속한 그룹에만 올릴 수 있어요."),
    INVALID_PRODUCT_COUNT(HttpStatus.BAD_REQUEST, "S011", "'살까 말까'는 상품 1개, '뭐 살까'는 상품 2개가 필요해요."),
    INVALID_STATE(HttpStatus.CONFLICT, "S012", "지금은 처리할 수 없는 요청이에요."),
    COMMENT_NOT_FOUND(HttpStatus.NOT_FOUND, "S013", "존재하지 않는 댓글입니다."),
    INVALID_PARENT_COMMENT(HttpStatus.BAD_REQUEST, "S014", "답글은 같은 살까말까의 댓글에만 한 단계로 달 수 있어요."),
    NOT_COMMENT_WRITER(HttpStatus.FORBIDDEN, "S015", "내가 쓴 댓글만 삭제할 수 있어요."),
    ;

    private final HttpStatus status;
    private final String code;
    private final String message;

    ShouldIBuyErrorCode(HttpStatus status, String code, String message) {
        this.status = status;
        this.code = code;
        this.message = message;
    }
}
