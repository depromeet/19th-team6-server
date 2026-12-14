package com.example.demo.entity.shouldibuy;

import com.example.demo.global.entity.BaseCreatedTimeEntity;
import com.example.demo.entity.member.Member;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLRestriction;

/**
 * 살까말까. type 에 따라 "살까 말까"(사 / 사지마) 또는 "뭐 살까"(ShouldIBuyProduct 중 선택).
 * 투표 수 캐시(voteCount, buyCount, notBuyCount, ShouldIBuyProduct.voteCount)는 동시성 때문에 엔티티에서 +1 하지 않고
 * Repository 조건부 UPDATE 로 갱신한다. voteCount 는 두 유형 공통 전체 투표 수로, 첫 투표 / 투표 취소 때만 바뀐다.
 * "뭐 살까"(CHOICE)는 가격 · 링크 · 사진을 선택지(ShouldIBuyProduct)마다 따로 가지므로
 * ShouldIBuyPost 의 price 는 0, linkUrl · imageUrl 은 null 이다.
 */
@Getter
@Entity
@Table(
        name = "should_i_buy_post",
        indexes = @Index(name = "idx_should_i_buy_post_status_closes", columnList = "status, closes_at")
)
@SQLRestriction("deleted_at IS NULL")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ShouldIBuyPost extends BaseCreatedTimeEntity {

    public static final int MAX_TITLE_LENGTH = 30;

    /** "0/200자" */
    public static final int MAX_CONTENT_LENGTH = 200;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id", nullable = false)
    private Member author;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private ShouldIBuyType type;

    @Column(nullable = false, length = MAX_TITLE_LENGTH)
    private String title;

    /** 이유 */
    @Column(length = MAX_CONTENT_LENGTH)
    private String content;

    /** BUY_OR_NOT 의 가격. CHOICE 는 0 (선택지마다 따로) */
    @Column(nullable = false)
    private int price;

    /** 상품 링크 (선택). CHOICE 는 null */
    @Column(name = "link_url", length = 500)
    private String linkUrl;

    /** CHOICE 는 null */
    @Column(name = "image_url", length = 500)
    private String imageUrl;

    /** 투표 마감 시간 */
    @Column(name = "closes_at", nullable = false)
    private LocalDateTime closesAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ShouldIBuyStatus status = ShouldIBuyStatus.OPEN;

    /** 전체 투표 수 (캐시, 두 유형 공통) */
    @Column(name = "vote_count", nullable = false)
    private int voteCount = 0;

    /** 사 투표 수 (캐시, BUY_OR_NOT) */
    @Column(name = "buy_count", nullable = false)
    private int buyCount = 0;

    /** 사지마 투표 수 (캐시, BUY_OR_NOT) */
    @Column(name = "not_buy_count", nullable = false)
    private int notBuyCount = 0;

    /** 마감 결정: 샀어요 / 안 샀어요 */
    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private ShouldIBuyDecision decision;

    /** CHOICE 에서 BUY 로 마감했을 때 산 선택지 ("A 화이트 샀어요") */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "purchased_product_id")
    private ShouldIBuyProduct purchasedProduct;

    /** 멤버들에게 한마디 */
    @Column(name = "closing_message", length = 100)
    private String closingMessage;

    /** 마감 시각 */
    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @Builder
    private ShouldIBuyPost(Member author, ShouldIBuyType type, String title, String content, int price,
                           String linkUrl, String imageUrl, LocalDateTime closesAt) {
        this.type = Objects.requireNonNull(type, "살까말까 유형은 필수입니다.");
        validateText(title, content);
        validateDetail(price, linkUrl, imageUrl);
        this.author = author;
        this.title = title;
        this.content = content;
        this.price = price;
        this.linkUrl = linkUrl;
        this.imageUrl = imageUrl;
        this.closesAt = closesAt;
    }

    /** 제목 · 이유는 투표가 시작돼도 바꿀 수 있다. */
    public void updateText(String title, String content) {
        validateText(title, content);
        this.title = title;
        this.content = content;
    }

    /** 가격 · 링크 · 이미지는 투표 전에만 바꿀 수 있다. (선택지는 ShouldIBuyProduct.update) */
    public void updateDetail(int price, String linkUrl, String imageUrl) {
        validateDetailEditable();
        validateDetail(price, linkUrl, imageUrl);
        this.price = price;
        this.linkUrl = linkUrl;
        this.imageUrl = imageUrl;
    }

    /** "투표가 시작돼서 제목과 이유만 바꿀 수 있어요" */
    public void validateDetailEditable() {
        if (hasVotes()) {
            throw new IllegalStateException("투표가 시작돼서 제목과 이유만 바꿀 수 있어요.");
        }
    }

    /**
     * 투표할 수 있는지: 작성자 본인("내 고민" 카드는 투표 버튼 비활성), 마감됨, 마감 시간 지남이면 불가.
     */
    public void validateVotable(Long memberId, LocalDateTime now) {
        if (isAuthor(memberId)) {
            throw new IllegalStateException("내가 올린 살까말까에는 투표할 수 없어요.");
        }
        if (isClosed() || isExpired(now)) {
            throw new IllegalStateException("마감된 살까말까에는 투표할 수 없어요.");
        }
    }

    /**
     * 마감. CHOICE + BUY 면 산 선택지가 필수, 그 외에는 선택지를 넘기지 않는다.
     */
    public void close(ShouldIBuyDecision decision, ShouldIBuyProduct purchasedProduct, String closingMessage) {
        if (isClosed()) {
            throw new IllegalStateException("이미 마감된 살까말까입니다.");
        }
        validatePurchasedProduct(decision, purchasedProduct);
        this.status = ShouldIBuyStatus.CLOSED;
        this.decision = decision;
        this.purchasedProduct = purchasedProduct;
        this.closingMessage = closingMessage;
        this.closedAt = LocalDateTime.now();
    }

    public void delete() {
        this.deletedAt = LocalDateTime.now();
    }

    public boolean hasVotes() {
        return voteCount > 0;
    }

    public boolean isChoice() {
        return type == ShouldIBuyType.CHOICE;
    }

    public boolean isClosed() {
        return status == ShouldIBuyStatus.CLOSED;
    }

    /** 마감 시간이 지났는지 (투표 가능 여부 판단용) */
    public boolean isExpired(LocalDateTime now) {
        return !now.isBefore(closesAt);
    }

    public boolean isAuthor(Long memberId) {
        return author.getId().equals(memberId);
    }

    private void validatePurchasedProduct(ShouldIBuyDecision decision, ShouldIBuyProduct product) {
        boolean needsProduct = isChoice() && decision == ShouldIBuyDecision.BUY;
        if (needsProduct && product == null) {
            throw new IllegalArgumentException("어떤 선택지를 샀는지 골라 주세요.");
        }
        if (!needsProduct && product != null) {
            throw new IllegalArgumentException("산 선택지는 '뭐 살까' 에서 샀을 때만 저장합니다.");
        }
        if (product != null && !product.belongsTo(this)) {
            throw new IllegalArgumentException("이 살까말까의 선택지가 아닙니다.");
        }
    }

    private static void validateText(String title, String content) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("제목을 입력해 주세요.");
        }
        if (lengthOf(title) > MAX_TITLE_LENGTH) {
            throw new IllegalArgumentException("제목은 최대 " + MAX_TITLE_LENGTH + "자까지 입력할 수 있어요.");
        }
        if (content != null && lengthOf(content) > MAX_CONTENT_LENGTH) {
            throw new IllegalArgumentException("이유는 최대 " + MAX_CONTENT_LENGTH + "자까지 입력할 수 있어요.");
        }
    }

    /** CHOICE 는 가격 · 링크 · 사진을 선택지에 저장하므로 ShouldIBuyPost 에는 넣지 않는다 (같은 정보가 두 곳에 저장되지 않게). */
    private void validateDetail(int price, String linkUrl, String imageUrl) {
        if (price < 0) {
            throw new IllegalArgumentException("가격은 0 이상이어야 합니다.");
        }
        if (isChoice() && (price != 0 || linkUrl != null || imageUrl != null)) {
            throw new IllegalArgumentException("'뭐 살까' 는 가격, 링크, 사진을 선택지마다 따로 입력합니다.");
        }
    }

    /** DB VARCHAR(n) 은 코드 포인트 기준으로 세므로 length() 대신 codePointCount 로 맞춘다. */
    private static int lengthOf(String text) {
        return text.codePointCount(0, text.length());
    }
}
