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

public record ShouldIBuyProductRequest(
        @Schema(description = "상품명 (선택, 30자)", example = "에어팟 프로 화이트", nullable = true)
        @Size(max = ShouldIBuyProduct.MAX_NAME_LENGTH, message = "상품명은 최대 30자까지 입력할 수 있어요.")
        String name,

        @Schema(description = "가격 (0 ~ 99,999,999)", example = "359000")
        @NotNull(message = "가격을 입력해 주세요.")
        @Min(value = 0, message = "가격은 0 이상이어야 합니다.")
        @Max(value = Transaction.MAX_AMOUNT, message = "최대 99,999,999원까지 입력할 수 있어요.")
        Integer price,

        @Schema(description = "상품 링크 (선택, http(s), 500자)", example = "https://shop.example.com/airpods", nullable = true)
        @Size(max = UrlRules.MAX_LENGTH, message = UrlRules.LENGTH_MESSAGE)
        @Pattern(regexp = UrlRules.PATTERN, message = UrlRules.PATTERN_MESSAGE)
        String linkUrl,

        @Schema(description = "사진 URL 0~3장 (사진 업로드 API 로 받은 imageUrl, 500자)")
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
