package com.example.demo.dto.shouldibuy;

import com.example.demo.entity.shouldibuy.ShouldIBuyProduct;
import com.example.demo.entity.shouldibuy.ShouldIBuyProductImage;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.Comparator;
import java.util.List;

public record ShouldIBuyProductResponse(
        @Schema(description = "상품 id", example = "10")
        Long id,
        @Schema(description = "상품명", nullable = true)
        String name,
        @Schema(description = "가격", example = "359000")
        int price,
        @Schema(description = "상품 링크", nullable = true)
        String linkUrl,
        @Schema(description = "사진 (순서대로)")
        List<String> imageUrls,
        @Schema(description = "이 상품 투표 수 (뭐 살까)", example = "3")
        int voteCount
) {

    public static ShouldIBuyProductResponse from(ShouldIBuyProduct product) {
        return new ShouldIBuyProductResponse(product.getId(), product.getName(), product.getPrice(),
                product.getLinkUrl(), imageUrlsOf(product), product.getVoteCount());
    }

    public static List<String> imageUrlsOf(ShouldIBuyProduct product) {
        return product.getImages().stream()
                .sorted(Comparator.comparingInt(ShouldIBuyProductImage::getSortOrder))
                .map(ShouldIBuyProductImage::getImageUrl)
                .toList();
    }
}
