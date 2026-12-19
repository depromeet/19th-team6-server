package com.example.demo.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.demo.entity.group.ChatMessage;
import com.example.demo.entity.group.GroupRoom;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.Provider;
import com.example.demo.entity.shouldibuy.CommentVisibility;
import com.example.demo.entity.shouldibuy.ShouldIBuyComment;
import com.example.demo.entity.shouldibuy.ShouldIBuyCommentImage;
import com.example.demo.entity.shouldibuy.ShouldIBuyPost;
import com.example.demo.entity.shouldibuy.ShouldIBuyProduct;
import com.example.demo.entity.shouldibuy.ShouldIBuyProductImage;
import com.example.demo.entity.shouldibuy.ShouldIBuyType;
import com.example.demo.global.config.ClockConfig;
import com.example.demo.global.config.JpaAuditingConfig;
import jakarta.persistence.PersistenceException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

/** 살까말까 상품 · 댓글 사진(cascade), 답글, 투표 스냅샷, 월말결산 메시지가 실제 DB(H2)에 저장되는지 확인한다. */
@DataJpaTest
@Import({JpaAuditingConfig.class, ClockConfig.class})
class ShouldIBuyChatMappingJpaTest {

    @Autowired
    private TestEntityManager em;

    private Member author;
    private Member friend;

    @BeforeEach
    void setUp() {
        author = em.persist(Member.create(Provider.KAKAO, "kakao-1", "작성자", null));
        friend = em.persist(Member.create(Provider.KAKAO, "kakao-2", "친구", null));
    }

    @Test
    void 상품과_사진이_함께_저장된다() {
        ShouldIBuyPost post = em.persist(post(ShouldIBuyType.BUY_OR_NOT));
        ShouldIBuyProduct product = em.persist(
                ShouldIBuyProduct.create(post, null, 189000, "https://link", List.of("a", "b"), 0));
        em.flush();
        em.clear();

        ShouldIBuyProduct found = em.find(ShouldIBuyProduct.class, product.getId());
        assertThat(found.getName()).isNull();
        assertThat(found.getImages()).extracting(ShouldIBuyProductImage::getImageUrl).containsExactly("a", "b");
    }

    @Test
    void 같은_순서의_상품은_두_번_저장할_수_없다() {
        ShouldIBuyPost post = em.persist(post(ShouldIBuyType.CHOICE));
        em.persist(ShouldIBuyProduct.create(post, "A", 1000, null, List.of(), 0));

        assertThatThrownBy(() -> {
            em.persist(ShouldIBuyProduct.create(post, "A2", 1000, null, List.of(), 0));
            em.flush();
        }).isInstanceOf(PersistenceException.class);
    }

    @Test
    void 답글과_투표_스냅샷_사진이_저장된다() {
        ShouldIBuyPost post = em.persist(post(ShouldIBuyType.CHOICE));
        ShouldIBuyProduct a = em.persist(ShouldIBuyProduct.create(post, "A", 1000, null, List.of(), 0));
        ShouldIBuyComment parent = em.persist(ShouldIBuyComment.create(post, null, friend, null,
                CommentVisibility.ALL, null, a, List.of("photo")));
        ShouldIBuyComment reply = em.persist(ShouldIBuyComment.create(post, parent, author, "고마워",
                CommentVisibility.MEMBERS_ONLY, null, null, null));
        em.flush();
        em.clear();

        ShouldIBuyComment foundParent = em.find(ShouldIBuyComment.class, parent.getId());
        assertThat(foundParent.getContent()).isNull();
        assertThat(foundParent.getVotedProduct().getId()).isEqualTo(a.getId());
        assertThat(foundParent.getImages()).extracting(ShouldIBuyCommentImage::getImageUrl).containsExactly("photo");
        assertThat(em.find(ShouldIBuyComment.class, reply.getId()).getParent().getId()).isEqualTo(parent.getId());
    }

    @Test
    void 월말결산_메시지가_저장된다() {
        GroupRoom group = em.persist(GroupRoom.create("절약방", null, "SAVE4821"));
        ChatMessage message = em.persist(ChatMessage.shareMonthlyRecap(group, author, YearMonth.of(2026, 12), -3000L));
        em.persist(ChatMessage.memberJoined(group, friend));
        em.flush();
        em.clear();

        ChatMessage found = em.find(ChatMessage.class, message.getId());
        assertThat(found.getRecapMonth()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(found.getRecapSavedAmount()).isEqualTo(-3000L);
    }

    private ShouldIBuyPost post(ShouldIBuyType type) {
        return ShouldIBuyPost.builder()
                .author(author)
                .type(type)
                .title("살까")
                .closesAt(LocalDateTime.now().plusDays(1))
                .build();
    }
}
