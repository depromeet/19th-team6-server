package com.example.demo.dto.shouldibuy;

import com.example.demo.entity.shouldibuy.ShouldIBuyProduct;
import com.example.demo.entity.transaction.Transaction;
import com.example.demo.global.validation.UploadedImageUrl;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/** 수정할 상품의 전체 값. name · linkUrl 이 null 이면 비운다. */
public record ShouldIBuyProductUpdateRequest(
        @Schema(description = "상품 id", example = "10")
        @NotNull(message = "상품 id 를 입력해 주세요.")
        Long productId,

        @Schema(description = "상품명 (null 이면 비움, 30자). 투표 후에는 기존 값과 같아야 함", nullable = true)
        @Size(max = ShouldIBuyProduct.MAX_NAME_LENGTH, message = "상품명은 최대 30자까지 입력할 수 있어요.")
        String name,

        @Schema(description = "가격. 투표 후에는 기존 값과 같아야 함", example = "359000")
        @NotNull(message = "가격을 입력해 주세요.")
        @Min(value = 0, message = "가격은 0 이상이어야 합니다.")
        @Max(value = Transaction.MAX_AMOUNT, message = "최대 99,999,999원까지 입력할 수 있어요.")
        Integer price,

        @Schema(description = "상품 링크 (null 이면 비움). 투표 후에도 변경 가능", nullable = true)
        @Size(max = UrlRules.MAX_LENGTH, message = UrlRules.LENGTH_MESSAGE)
        @Pattern(regexp = UrlRules.PATTERN, message = UrlRules.PATTERN_MESSAGE)
        String linkUrl,

        @Schema(description = "사진 URL 0~3장 (사진 업로드 API 로 받은 imageUrl, 순서대로). 투표 후에는 기존 값과 같아야 함")
        @Size(max = UrlRules.MAX_IMAGE_COUNT, message = "사진은 최대 3장까지 올릴 수 있어요.")
        List<@NotNull(message = "사진 주소가 비어 있습니다.")
             @Size(max = UrlRules.MAX_LENGTH, message = UrlRules.LENGTH_MESSAGE)
             @Pattern(regexp = UrlRules.PATTERN, message = UrlRules.PATTERN_MESSAGE)
             @UploadedImageUrl String> imageUrls
) {

    public List<String> imageUrlsOrEmpty() {
        return imageUrls == null ? List.of() : imageUrls;
    }
}
