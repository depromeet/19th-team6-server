package com.example.demo.entity.community;

import java.util.List;

/** 커뮤니티 글 · 댓글 사진 URL 목록 검증 */
final class CommunityImageUrls {

    static final int MAX_COUNT = 3;
    static final int MAX_LENGTH = 500;

    private CommunityImageUrls() {
    }

    static List<String> validate(List<String> urls) {
        List<String> values = urls == null ? List.of() : urls;
        if (values.size() > MAX_COUNT) {
            throw new IllegalArgumentException("사진은 최대 " + MAX_COUNT + "장까지 올릴 수 있어요.");
        }
        for (String url : values) {
            if (url == null || url.isBlank()) {
                throw new IllegalArgumentException("사진 주소가 비어 있습니다.");
            }
            if (url.length() > MAX_LENGTH) {
                throw new IllegalArgumentException("사진 주소는 최대 " + MAX_LENGTH + "자까지 저장할 수 있어요.");
            }
        }
        return values;
    }

    /** DB VARCHAR(n) 은 코드 포인트 기준으로 세므로 length() 대신 codePointCount 로 맞춘다. */
    static int lengthOf(String text) {
        return text.codePointCount(0, text.length());
    }
}
