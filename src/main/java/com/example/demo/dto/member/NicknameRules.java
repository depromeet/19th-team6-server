package com.example.demo.dto.member;

/** 닉네임 · 커뮤니티 닉네임 규칙: 1~10자, 한글 · 영어 · 숫자만, 공백 불가 (프로필 수정 · 커뮤니티 프로필 · 온보딩 공통) */
public final class NicknameRules {

    public static final String PATTERN = "^[가-힣a-zA-Z0-9]{1,10}$";
    public static final String PATTERN_MESSAGE = "닉네임은 공백 없이 한글, 영어, 숫자 1~10자로 입력해 주세요.";
    public static final String REQUIRED_MESSAGE = "닉네임을 입력해 주세요.";

    private NicknameRules() {
    }
}
