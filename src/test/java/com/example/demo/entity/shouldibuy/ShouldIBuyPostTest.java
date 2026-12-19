package com.example.demo.entity.shouldibuy;

import static com.example.demo.entity.shouldibuy.ShouldIBuyFixtures.post;
import static com.example.demo.entity.shouldibuy.ShouldIBuyFixtures.product;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class ShouldIBuyPostTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 18, 12, 0);

    @Test
    void 살까말까도_샀으면_산_상품을_저장한다() {
        ShouldIBuyPost post = post(1L, ShouldIBuyType.BUY_OR_NOT);
        ShouldIBuyProduct product = product(10L, post, 0);

        post.close(ShouldIBuyDecision.BUY, product, "샀어요", NOW);

        assertThat(post.isClosed()).isTrue();
        assertThat(post.getPurchasedProduct()).isSameAs(product);
    }

    @Test
    void 뭐살까도_샀으면_산_선택지를_저장한다() {
        ShouldIBuyPost post = post(1L, ShouldIBuyType.CHOICE);
        product(10L, post, 0);
        ShouldIBuyProduct b = product(11L, post, 1);

        post.close(ShouldIBuyDecision.BUY, b, null, NOW);

        assertThat(post.getPurchasedProduct()).isSameAs(b);
    }

    @Test
    void 샀는데_상품이_없으면_예외() {
        ShouldIBuyPost post = post(1L, ShouldIBuyType.BUY_OR_NOT);

        assertThatThrownBy(() -> post.close(ShouldIBuyDecision.BUY, null, null, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 안_샀으면_상품을_넘길_수_없다() {
        ShouldIBuyPost post = post(1L, ShouldIBuyType.BUY_OR_NOT);
        ShouldIBuyProduct product = product(10L, post, 0);

        assertThatThrownBy(() -> post.close(ShouldIBuyDecision.NOT_BUY, product, null, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        post.close(ShouldIBuyDecision.NOT_BUY, null, null, NOW);
        assertThat(post.getPurchasedProduct()).isNull();
    }

    @Test
    void 다른_살까말까의_상품은_저장할_수_없다() {
        ShouldIBuyPost post = post(1L, ShouldIBuyType.BUY_OR_NOT);
        ShouldIBuyProduct other = product(20L, post(2L, ShouldIBuyType.BUY_OR_NOT), 0);

        assertThatThrownBy(() -> post.close(ShouldIBuyDecision.BUY, other, null, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
