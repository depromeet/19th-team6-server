package com.example.demo.dto.image;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

public record PresignedUrlResponse(
        @Schema(description = "사진을 PUT 할 주소 (요청 때 보낸 Content-Type · 크기 그대로)")
        String uploadUrl,

        @Schema(description = "업로드 후 글 · 댓글 · 채팅 요청에 넣을 사진 주소",
                example = "https://cdn.example.com/should_i_buy/7/2026/12/25/0b6f…e1.jpg")
        String imageUrl,

        @Schema(description = "uploadUrl 만료 시각 (한국 시간, 발급 후 5분)", example = "2026-12-25T12:05:00+09:00")
        LocalDateTime expiresAt
) {
}
