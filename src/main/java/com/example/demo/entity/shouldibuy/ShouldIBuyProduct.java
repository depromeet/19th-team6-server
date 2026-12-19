package com.example.demo.entity.shouldibuy;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 살까말까 상품. 두 유형 모두 상품 정보(이름 · 가격 · 링크 · 사진)는 여기에 저장한다.
 * <ul>
 *     <li>BUY_OR_NOT("살까 말까"): 1개 (sortOrder 0)</li>
 *     <li>CHOICE("뭐 살까"): 2개 (A = sortOrder 0, B = sortOrder 1)</li>
 * </ul>
 * sortOrder 범위와 (should_i_buy_post_id, sort_order) 유니크 제약으로 유형별 최대 개수를 지킨다.
 * voteCount 는 CHOICE 투표 수 캐시로, ShouldIBuyPost.buyCount 와 같이 Repository 조건부 UPDATE 로 갱신한다.
 */
@Getter
@Entity
@Table(
        name = "should_i_buy_product",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_product_should_i_buy_post_order",
                columnNames = {"should_i_buy_post_id", "sort_order"}
        )
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ShouldIBuyProduct {

    public static final int MAX_NAME_LENGTH = 30;
    public static final int MAX_IMAGE_COUNT = 3;
    public static final int MAX_URL_LENGTH = 500;
    public static final int BUY_OR_NOT_PRODUCT_COUNT = 1;
    public static final int CHOICE_PRODUCT_COUNT = 2;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "should_i_buy_post_id", nullable = false)
    private ShouldIBuyPost shouldIBuyPost;

    /** 상품명 (선택) */
    @Column(length = MAX_NAME_LENGTH)
    private String name;

    @Column(nullable = false)
    private int price;

    @Column(name = "link_url", length = MAX_URL_LENGTH)
    private String linkUrl;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    /** 이 선택지 투표 수 (캐시, CHOICE) */
    @Column(name = "vote_count", nullable = false)
    private int voteCount = 0;

    /** 사진 0~3장 */
    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    private List<ShouldIBuyProductImage> images = new ArrayList<>();

    private ShouldIBuyProduct(ShouldIBuyPost shouldIBuyPost, String name, int price, String linkUrl, int sortOrder) {
        this.shouldIBuyPost = shouldIBuyPost;
        this.name = name;
        this.price = price;
        this.linkUrl = linkUrl;
        this.sortOrder = sortOrder;
    }

    public static ShouldIBuyProduct create(ShouldIBuyPost shouldIBuyPost, String name, int price, String linkUrl,
                                           List<String> imageUrls, int sortOrder) {
        shouldIBuyPost.validateDetailEditable();
        validateSortOrder(shouldIBuyPost, sortOrder);
        validate(name, price, linkUrl);
        ShouldIBuyProduct product = new ShouldIBuyProduct(shouldIBuyPost, name, price, linkUrl, sortOrder);
        product.replaceImages(imageUrls);
        return product;
    }

    /** 투표가 시작되면 상품은 수정할 수 없다. 사진은 넘긴 목록으로 통째로 바꾼다. */
    public void update(String name, int price, String linkUrl, List<String> imageUrls) {
        shouldIBuyPost.validateDetailEditable();
        validate(name, price, linkUrl);
        this.name = name;
        this.price = price;
        this.linkUrl = linkUrl;
        replaceImages(imageUrls);
    }

    /** 링크는 투표가 시작된 뒤에도 바꿀 수 있다. */
    public void updateLink(String linkUrl) {
        validate(name, price, linkUrl);
        this.linkUrl = linkUrl;
    }

    public boolean belongsTo(ShouldIBuyPost shouldIBuyPost) {
        return this.shouldIBuyPost.getId().equals(shouldIBuyPost.getId());
    }

    private void replaceImages(List<String> imageUrls) {
        List<String> urls = imageUrls == null ? List.of() : imageUrls;
        ImageUrls.validate(urls, MAX_IMAGE_COUNT, MAX_URL_LENGTH);
        images.clear();
        for (int i = 0; i < urls.size(); i++) {
            images.add(new ShouldIBuyProductImage(this, urls.get(i), i));
        }
    }

    private static void validateSortOrder(ShouldIBuyPost shouldIBuyPost, int sortOrder) {
        int maxCount = shouldIBuyPost.isChoice() ? CHOICE_PRODUCT_COUNT : BUY_OR_NOT_PRODUCT_COUNT;
        if (sortOrder < 0 || sortOrder >= maxCount) {
            throw new IllegalArgumentException(shouldIBuyPost.isChoice()
                    ? "'뭐 살까' 상품은 " + CHOICE_PRODUCT_COUNT + "개입니다."
                    : "'살까 말까' 상품은 " + BUY_OR_NOT_PRODUCT_COUNT + "개입니다.");
        }
    }

    private static void validate(String name, int price, String linkUrl) {
        if (name != null && name.codePointCount(0, name.length()) > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("상품명은 최대 " + MAX_NAME_LENGTH + "자까지 입력할 수 있어요.");
        }
        if (price < 0) {
            throw new IllegalArgumentException("가격은 0 이상이어야 합니다.");
        }
        if (linkUrl != null && linkUrl.length() > MAX_URL_LENGTH) {
            throw new IllegalArgumentException("링크는 최대 " + MAX_URL_LENGTH + "자까지 입력할 수 있어요.");
        }
    }
}
