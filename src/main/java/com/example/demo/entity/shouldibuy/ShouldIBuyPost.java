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
 * 상품 정보(이름 · 가격 · 링크 · 사진)는 두 유형 모두 ShouldIBuyProduct 에 저장한다 (BUY_OR_NOT 1개, CHOICE 2개).
 */
@Getter
@Entity
@Table(
        name = "should_i_buy_post",
        indexes = {
                @Index(name = "idx_should_i_buy_post_status_closes", columnList = "status, closes_at"),
                @Index(name = "idx_should_i_buy_post_community", columnList = "community_public, created_at, id")
        }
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

    /** BUY 로 마감했을 때 산 상품. BUY_OR_NOT 은 그 1개, CHOICE 는 고른 선택지 ("A 화이트 샀어요") */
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

    /** 커뮤니티 피드에 공개하는지 (true 만 공개, 기존 글은 null). 작성 API 연결은 별도 작업. */
    @Column(name = "community_public")
    private Boolean communityPublic;

    @Builder
    private ShouldIBuyPost(Member author, ShouldIBuyType type, String title, String content, LocalDateTime closesAt) {
        this.type = Objects.requireNonNull(type, "살까말까 유형은 필수입니다.");
        validateText(title, content);
        this.author = author;
        this.title = title;
        this.content = content;
        this.closesAt = closesAt;
    }

    /** 제목 · 이유는 투표가 시작돼도 바꿀 수 있다. */
    public void updateText(String title, String content) {
        validateText(title, content);
        this.title = title;
        this.content = content;
    }

    /** 상품명 · 가격 · 사진은 투표 전에만 바꿀 수 있다. 링크는 ShouldIBuyProduct.updateLink 로 투표 후에도 바꿀 수 있다. */
    public void validateDetailEditable() {
        if (hasVotes()) {
            throw new IllegalStateException("투표가 시작돼서 제목, 내용, 링크만 바꿀 수 있어요.");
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
     * 마감. BUY 면 산 상품이 필수(두 유형 공통), NOT_BUY 면 상품을 넘기지 않는다.
     * now 는 서비스가 주입받은 Clock(Asia/Seoul) 기준 시각 (closesAt 과 같은 기준).
     */
    public void close(ShouldIBuyDecision decision, ShouldIBuyProduct purchasedProduct, String closingMessage,
                      LocalDateTime now) {
        if (isClosed()) {
            throw new IllegalStateException("이미 마감된 살까말까입니다.");
        }
        validatePurchasedProduct(decision, purchasedProduct);
        this.status = ShouldIBuyStatus.CLOSED;
        this.decision = decision;
        this.purchasedProduct = purchasedProduct;
        this.closingMessage = closingMessage;
        this.closedAt = Objects.requireNonNull(now);
    }

    /** now 는 Clock(Asia/Seoul) 기준 시각 */
    public void delete(LocalDateTime now) {
        this.deletedAt = Objects.requireNonNull(now);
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
        Objects.requireNonNull(decision, "마감 결정은 필수입니다.");
        boolean needsProduct = decision == ShouldIBuyDecision.BUY;
        if (needsProduct && product == null) {
            throw new IllegalArgumentException("어떤 상품을 샀는지 골라 주세요.");
        }
        if (!needsProduct && product != null) {
            throw new IllegalArgumentException("산 상품은 샀을 때만 저장합니다.");
        }
        if (product != null && !product.belongsTo(this)) {
            throw new IllegalArgumentException("이 살까말까의 상품이 아닙니다.");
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

    /** DB VARCHAR(n) 은 코드 포인트 기준으로 세므로 length() 대신 codePointCount 로 맞춘다. */
    private static int lengthOf(String text) {
        return text.codePointCount(0, text.length());
    }
}
