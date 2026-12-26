package com.example.demo.dto.group;

import com.example.demo.dto.shouldibuy.UrlRules;
import com.example.demo.global.validation.UploadedImageUrl;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** TEXT 는 content(1~1000자)만, IMAGE 는 imageUrl(http(s), 500자)만 보낸다. */
public record ChatMessageSendRequest(
        @Schema(description = "TEXT / IMAGE", example = "TEXT")
        @NotNull(message = "메시지 종류를 선택해 주세요.")
        ChatSendType type,

        @Schema(description = "TEXT 내용 (1000자)", example = "오늘 학식 먹었어", nullable = true)
        @Size(max = 1000, message = "메시지는 최대 1000자까지 보낼 수 있어요.")
        String content,

        @Schema(description = "IMAGE 사진 URL (사진 업로드 API 로 받은 imageUrl, 500자)", example = "https://img.example.com/1.png", nullable = true)
        @Size(max = UrlRules.MAX_LENGTH, message = UrlRules.LENGTH_MESSAGE)
        @Pattern(regexp = UrlRules.PATTERN, message = UrlRules.PATTERN_MESSAGE)
        @UploadedImageUrl
        String imageUrl
) {
}
