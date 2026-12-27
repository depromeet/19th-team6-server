package com.example.demo.service.shouldibuy;

/** 살까말까를 보는 사람: 작성자 / 공유 그룹의 현재 멤버 / 그 밖의 커뮤니티 사용자(커뮤니티 공개 글만) */
enum ShouldIBuyViewer {
    AUTHOR,
    MEMBER,
    COMMUNITY;

    /** 작성자를 커뮤니티 닉네임으로, 그룹 정보는 숨겨서 보여 줘야 하는지 */
    boolean isCommunity() {
        return this == COMMUNITY;
    }
}
