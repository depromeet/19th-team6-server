package com.example.demo.service.group;

import java.security.SecureRandom;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * 초대코드: 영문 대문자 4자 + 숫자 4자 (SAVE4821). 추측하기 어렵게 SecureRandom 으로 만든다.
 * 입력은 소문자를 허용하고 하이픈 · 공백을 무시한다 (save-4821 → SAVE4821).
 */
@Component
public class InviteCodeGenerator {

    private static final String LETTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String DIGITS = "0123456789";
    private static final int PART_LENGTH = 4;
    private static final Pattern FORMAT = Pattern.compile("^[A-Z]{4}[0-9]{4}$");
    private static final Pattern IGNORED = Pattern.compile("[\\s-]");

    private final SecureRandom random = new SecureRandom();

    public String generate() {
        StringBuilder code = new StringBuilder(PART_LENGTH * 2);
        for (int i = 0; i < PART_LENGTH; i++) {
            code.append(LETTERS.charAt(random.nextInt(LETTERS.length())));
        }
        for (int i = 0; i < PART_LENGTH; i++) {
            code.append(DIGITS.charAt(random.nextInt(DIGITS.length())));
        }
        return code.toString();
    }

    /** 사용자가 입력한 코드를 저장 형식으로 맞춘다. */
    public static String normalize(String input) {
        return IGNORED.matcher(input).replaceAll("").toUpperCase(Locale.ROOT);
    }

    public static boolean isValidFormat(String code) {
        return FORMAT.matcher(code).matches();
    }
}
