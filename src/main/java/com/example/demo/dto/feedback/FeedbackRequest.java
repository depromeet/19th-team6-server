package com.example.demo.dto.feedback;

import com.example.demo.entity.feedback.Feedback;
import com.example.demo.entity.feedback.FeedbackType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record FeedbackRequest(
        @Schema(description = """
                종류: FEATURE(기능 제안) / BUG(오류 신고) / IMPROVEMENT(개선 요청) / PRAISE(칭찬) /
                ACCOUNT(계정 문의) / REPORT(신고) / ETC(기타)""", example = "FEATURE")
        @NotNull(message = "의견 종류를 선택해 주세요.")
        FeedbackType type,

        @Schema(description = "내용 (1~500자)", example = "다크 모드가 있으면 좋겠어요.")
        @NotBlank(message = "내용을 입력해 주세요.")
        @Size(max = Feedback.MAX_CONTENT_LENGTH, message = "내용은 최대 500자까지 입력할 수 있어요.")
        String content
) {
}
