package com.example.demo.dto.shouldibuy;

import com.example.demo.entity.shouldibuy.ShouldIBuyPost;
import com.example.demo.entity.shouldibuy.ShouldIBuyType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record ShouldIBuyCreateRequest(
        @Schema(description = "유형: BUY_OR_NOT(살까 말까, 상품 1개) / CHOICE(뭐 살까, 상품 2개)", example = "BUY_OR_NOT")
        @NotNull(message = "유형을 선택해 주세요.")
        ShouldIBuyType type,

        @Schema(description = "제목 (30자)", example = "에어팟 살까 말까")
        @NotBlank(message = "제목을 입력해 주세요.")
        @Size(max = ShouldIBuyPost.MAX_TITLE_LENGTH, message = "제목은 최대 30자까지 입력할 수 있어요.")
        String title,

        @Schema(description = "이유 (선택, 200자)", example = "지금 쓰는 게 고장났어요", nullable = true)
        @Size(max = ShouldIBuyPost.MAX_CONTENT_LENGTH, message = "내용은 최대 200자까지 입력할 수 있어요.")
        String content,

        @Schema(description = "상품 (BUY_OR_NOT 1개, CHOICE 2개 - A, B 순서)")
        @NotEmpty(message = "상품을 입력해 주세요.")
        @Size(max = 2, message = "상품은 최대 2개입니다.")
        List<@Valid @NotNull ShouldIBuyProductRequest> products,

        @Schema(description = "올릴 그룹 id (1개 이상, 모두 내가 속한 그룹)", example = "[1, 2]")
        @NotEmpty(message = "올릴 그룹을 골라 주세요.")
        List<@NotNull Long> groupIds,

        @Schema(description = "투표 기간", example = "H24")
        @NotNull(message = "투표 기간을 선택해 주세요.")
        ShouldIBuyDuration duration
) {
}
