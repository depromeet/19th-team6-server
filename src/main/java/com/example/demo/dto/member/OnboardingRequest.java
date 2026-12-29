package com.example.demo.dto.member;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record OnboardingRequest(
        @Schema(description = "닉네임 (1~10자, 한글 · 영어 · 숫자, 공백 불가)", example = "뭉치")
        @NotNull(message = NicknameRules.REQUIRED_MESSAGE)
        @Pattern(regexp = NicknameRules.PATTERN, message = NicknameRules.PATTERN_MESSAGE)
        String nickname,

        @Schema(description = "(필수) 만 14세 이상입니다", example = "true")
        @NotNull(message = REQUIRED_AGREEMENT_MESSAGE)
        @AssertTrue(message = REQUIRED_AGREEMENT_MESSAGE)
        Boolean agreeAge14,

        @Schema(description = "(필수) 서비스 이용약관 동의", example = "true")
        @NotNull(message = REQUIRED_AGREEMENT_MESSAGE)
        @AssertTrue(message = REQUIRED_AGREEMENT_MESSAGE)
        Boolean agreeTerms,

        @Schema(description = "(필수) 개인정보 수집 · 이용 동의", example = "true")
        @NotNull(message = REQUIRED_AGREEMENT_MESSAGE)
        @AssertTrue(message = REQUIRED_AGREEMENT_MESSAGE)
        Boolean agreePrivacy,

        @Schema(description = "(선택) 마케팅 정보 수신 동의. 생략하거나 null 이면 false", nullable = true, example = "false")
        Boolean agreeMarketing
) {

    static final String REQUIRED_AGREEMENT_MESSAGE = "필수 약관에 모두 동의해 주세요.";

    public boolean marketingAgreed() {
        return Boolean.TRUE.equals(agreeMarketing);
    }
}
