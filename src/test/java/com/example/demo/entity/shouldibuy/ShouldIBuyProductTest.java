package com.example.demo.entity.shouldibuy;

import static com.example.demo.entity.shouldibuy.ShouldIBuyFixtures.post;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class ShouldIBuyProductTest {

    @Test
    void 살까말까에도_상품을_1개_만들_수_있고_이름은_선택이다() {
        ShouldIBuyPost post = post(1L, ShouldIBuyType.BUY_OR_NOT);

        ShouldIBuyProduct product = ShouldIBuyProduct.create(post, null, 189000, "https://link", List.of(), 0);

        assertThat(product.getName()).isNull();
        assertThat(product.getPrice()).isEqualTo(189000);
    }

    @Test
    void 살까말까는_두번째_상품을_만들_수_없다() {
        ShouldIBuyPost post = post(1L, ShouldIBuyType.BUY_OR_NOT);

        assertThatThrownBy(() -> ShouldIBuyProduct.create(post, null, 1000, null, List.of(), 1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 뭐살까는_상품_2개까지() {
        ShouldIBuyPost post = post(1L, ShouldIBuyType.CHOICE);

        ShouldIBuyProduct.create(post, "A", 1000, null, List.of(), 0);
        ShouldIBuyProduct.create(post, "B", 1000, null, List.of(), 1);
        assertThatThrownBy(() -> ShouldIBuyProduct.create(post, "C", 1000, null, List.of(), 2))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 상품명은_30자까지() {
        ShouldIBuyPost post = post(1L, ShouldIBuyType.CHOICE);

        ShouldIBuyProduct.create(post, "가".repeat(30), 1000, null, List.of(), 0);
        assertThatThrownBy(() -> ShouldIBuyProduct.create(post, "가".repeat(31), 1000, null, List.of(), 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 사진은_순서대로_최대_3장() {
        ShouldIBuyPost post = post(1L, ShouldIBuyType.BUY_OR_NOT);

        ShouldIBuyProduct product = ShouldIBuyProduct.create(post, null, 1000, null, List.of("a", "b", "c"), 0);

        assertThat(product.getImages()).extracting(ShouldIBuyProductImage::getImageUrl).containsExactly("a", "b", "c");
        assertThat(product.getImages()).extracting(ShouldIBuyProductImage::getSortOrder).containsExactly(0, 1, 2);
        assertThatThrownBy(() -> ShouldIBuyProduct.create(post, null, 1000, null, List.of("a", "b", "c", "d"), 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 수정하면_사진을_통째로_바꾼다() {
        ShouldIBuyPost post = post(1L, ShouldIBuyType.BUY_OR_NOT);
        ShouldIBuyProduct product = ShouldIBuyProduct.create(post, null, 1000, null, List.of("a", "b"), 0);

        product.update("새 이름", 2000, null, List.of("c"));

        assertThat(product.getImages()).extracting(ShouldIBuyProductImage::getImageUrl).containsExactly("c");
        product.update("새 이름", 2000, null, null);
        assertThat(product.getImages()).isEmpty();
    }

    @Test
    void 투표가_시작되면_상품을_수정할_수_없다() {
        ShouldIBuyPost post = post(1L, ShouldIBuyType.BUY_OR_NOT);
        ShouldIBuyProduct product = ShouldIBuyProduct.create(post, null, 1000, null, List.of(), 0);
        ReflectionTestUtils.setField(post, "voteCount", 1);

        assertThatThrownBy(() -> product.update(null, 2000, null, List.of()))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void 투표가_시작돼도_링크는_바꿀_수_있다() {
        ShouldIBuyPost post = post(1L, ShouldIBuyType.BUY_OR_NOT);
        ShouldIBuyProduct product = ShouldIBuyProduct.create(post, "이름", 1000, "https://old", List.of(), 0);
        ReflectionTestUtils.setField(post, "voteCount", 1);

        product.updateLink("https://new");
        assertThat(product.getLinkUrl()).isEqualTo("https://new");
        product.updateLink(null);
        assertThat(product.getLinkUrl()).isNull();
        assertThatThrownBy(() -> product.updateLink("https://" + "a".repeat(500)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
