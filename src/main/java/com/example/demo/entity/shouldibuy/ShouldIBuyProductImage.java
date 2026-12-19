package com.example.demo.entity.shouldibuy;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 살까말까 상품 사진 (상품당 0~3장). ShouldIBuyProduct 가 cascade 로 함께 저장 · 교체한다.
 */
@Getter
@Entity
@Table(
        name = "should_i_buy_product_image",
        indexes = @Index(name = "idx_product_image_product_order", columnList = "product_id, sort_order")
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ShouldIBuyProductImage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id", nullable = false)
    private ShouldIBuyProduct product;

    @Column(name = "image_url", nullable = false, length = 500)
    private String imageUrl;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    ShouldIBuyProductImage(ShouldIBuyProduct product, String imageUrl, int sortOrder) {
        this.product = product;
        this.imageUrl = imageUrl;
        this.sortOrder = sortOrder;
    }
}
