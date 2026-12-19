package com.example.demo.dto.shouldibuy;

/** 그룹의 살까말까 필터. CLOSED = 시간이 지났거나(DECIDING) 결정된(DECIDED) 글 */
public enum GroupShouldIBuyFilter {
    ALL,
    BOUGHT,
    NOT_BOUGHT,
    OPEN,
    CLOSED
}
