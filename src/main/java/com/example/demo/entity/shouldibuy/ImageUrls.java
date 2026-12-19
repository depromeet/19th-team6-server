package com.example.demo.entity.shouldibuy;

import java.util.List;

/** 살까말까 상품 · 댓글 사진 URL 목록 검증 */
final class ImageUrls {

    private ImageUrls() {
    }

    static void validate(List<String> urls, int maxCount, int maxLength) {
        if (urls.size() > maxCount) {
            throw new IllegalArgumentException("사진은 최대 " + maxCount + "장까지 올릴 수 있어요.");
        }
        for (String url : urls) {
            if (url == null || url.isBlank()) {
                throw new IllegalArgumentException("사진 주소가 비어 있습니다.");
            }
            if (url.length() > maxLength) {
                throw new IllegalArgumentException("사진 주소는 최대 " + maxLength + "자까지 저장할 수 있어요.");
            }
        }
    }
}
