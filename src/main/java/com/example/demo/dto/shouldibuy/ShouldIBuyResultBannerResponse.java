package com.example.demo.dto.shouldibuy;

import com.example.demo.entity.shouldibuy.ShouldIBuyPost;
import com.example.demo.entity.shouldibuy.ShouldIBuyType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

/** 홈 결과 배너 ("{title} 어떤 걸로 결정했나요?"). 투표가 마감됐는데 아직 결정하지 않은 내 글. */
public record ShouldIBuyResultBannerResponse(
        @Schema(description = "살까말까 id", example = "12")
        Long shouldIBuyId,
        @Schema(description = "유형: BUY_OR_NOT(살까 말까) / CHOICE(뭐 살까)", example = "CHOICE")
        ShouldIBuyType type,
        @Schema(description = "제목", example = "감귤 철이긴가...")
        String title,
        @Schema(description = "투표 마감 시각 (한국 시간)")
        LocalDateTime closedAt
) {

    public static ShouldIBuyResultBannerResponse from(ShouldIBuyPost post) {
        return new ShouldIBuyResultBannerResponse(post.getId(), post.getType(), post.getTitle(), post.getClosesAt());
    }
}
