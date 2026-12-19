package com.example.demo.dto.shouldibuy;

/** 링크 · 사진 URL 규칙: http(s) URL 만, 500자까지 */
public final class UrlRules {

    public static final String PATTERN = "^https?://\\S+$";
    public static final String PATTERN_MESSAGE = "http 또는 https 주소만 입력할 수 있어요.";
    public static final int MAX_LENGTH = 500;
    public static final String LENGTH_MESSAGE = "주소는 최대 500자까지 입력할 수 있어요.";
    public static final int MAX_IMAGE_COUNT = 3;

    private UrlRules() {
    }
}
