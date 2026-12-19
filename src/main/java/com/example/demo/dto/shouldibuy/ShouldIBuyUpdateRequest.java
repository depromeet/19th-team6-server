package com.example.demo.dto.shouldibuy;

import com.example.demo.entity.shouldibuy.ShouldIBuyPost;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 수정 후의 전체 값을 보낸다 (content · linkUrl · name 이 null 이면 비움). 유형 · 마감 시간은 바꿀 수 없다.
 * 투표가 있으면 상품명 · 가격 · 사진 · 공개 그룹은 기존 값과 같아야 한다 (다르면 409).
 */
public record ShouldIBuyUpdateRequest(
        @Schema(description = "제목 (30자)", example = "에어팟 살까 말까")
        @NotBlank(message = "제목을 입력해 주세요.")
        @Size(max = ShouldIBuyPost.MAX_TITLE_LENGTH, message = "제목은 최대 30자까지 입력할 수 있어요.")
        String title,

        @Schema(description = "이유 (null 이면 비움, 200자)", nullable = true)
        @Size(max = ShouldIBuyPost.MAX_CONTENT_LENGTH, message = "내용은 최대 200자까지 입력할 수 있어요.")
        String content,

        @Schema(description = "상품 전체 (productId 로 구분, 기존 상품과 같은 개수)")
        @NotEmpty(message = "상품을 입력해 주세요.")
        List<@Valid @NotNull ShouldIBuyProductUpdateRequest> products,

        @Schema(description = "공개 그룹 id (1개 이상). 작성자가 나간 그룹의 공유는 그대로 유지", example = "[1, 2]")
        @NotEmpty(message = "올릴 그룹을 골라 주세요.")
        List<@NotNull Long> groupIds
) {
}
