package com.example.demo.dto.image;

import java.util.Locale;

/** 사진을 어디에 쓰는지. S3 키의 첫 경로가 된다 (소문자). */
public enum ImagePurpose {
    SHOULD_I_BUY,
    COMMENT,
    CHAT,
    COMMUNITY,
    PROFILE;

    public String keyPrefix() {
        return name().toLowerCase(Locale.ROOT);
    }
}
