package com.example.demo.dto.member;

/** 닉네임 · 커뮤니티 닉네임 규칙: 1~10자, 한글(완성형 · 자음 · 모음) · 영어 · 숫자만, 공백 · 특수문자 불가 (프로필 수정 · 커뮤니티 프로필 · 온보딩 공통) */
public final class NicknameRules {

    public static final String PATTERN = "^[가-힣ㄱ-ㅎㅏ-ㅣa-zA-Z0-9]{1,10}$";
    public static final String PATTERN_MESSAGE = "닉네임은 공백 · 특수문자 없이 한글(자음 · 모음 포함), 영어, 숫자 1~10자로 입력해 주세요.";
    public static final String REQUIRED_MESSAGE = "닉네임을 입력해 주세요.";

    private NicknameRules() {
    }
}
