package com.example.demo.ask.entity;

import com.example.demo.global.entity.BaseCreatedTimeEntity;
import com.example.demo.member.entity.Member;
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
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLRestriction;

/**
 * 살까말까.
 * buyCount / notBuyCount 는 투표 수 캐시로, 동시성 때문에 엔티티에서 +1 하지 않고 Repository 조건부 UPDATE 로 갱신한다.
 */
@Getter
@Entity
@Table(
        name = "ask",
        indexes = @Index(name = "idx_ask_status_deadline", columnList = "status, deadline_at")
)
@SQLRestriction("deleted_at IS NULL")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Ask extends BaseCreatedTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id", nullable = false)
    private Member author;

    @Column(nullable = false, length = 50)
    private String title;

    @Column(length = 200)
    private String content;

    @Column(nullable = false)
    private int price;

    @Column(name = "image_url", length = 500)
    private String imageUrl;

    /** 투표 마감 시간 */
    @Column(name = "deadline_at", nullable = false)
    private LocalDateTime deadlineAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private AskStatus status = AskStatus.OPEN;

    /** 사 투표 수 (캐시) */
    @Column(name = "buy_count", nullable = false)
    private int buyCount = 0;

    /** 사지마 투표 수 (캐시) */
    @Column(name = "not_buy_count", nullable = false)
    private int notBuyCount = 0;

    /** 마감 결정: 살래요 / 안살래요 */
    @Enumerated(EnumType.STRING)
    @Column(length = 10)
    private AskDecision decision;

    /** 멤버들에게 한마디 */
    @Column(name = "closing_message", length = 100)
    private String closingMessage;

    /** 마감 시각 */
    @Column(name = "closed_at")
    private LocalDateTime closedAt;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @Builder
    private Ask(Member author, String title, String content, int price, String imageUrl, LocalDateTime deadlineAt) {
        if (price < 0) {
            throw new IllegalArgumentException("가격은 0 이상이어야 합니다.");
        }
        this.author = author;
        this.title = title;
        this.content = content;
        this.price = price;
        this.imageUrl = imageUrl;
        this.deadlineAt = deadlineAt;
    }

    public void close(AskDecision decision, String closingMessage) {
        if (isClosed()) {
            throw new IllegalStateException("이미 마감된 살까말까입니다.");
        }
        this.status = AskStatus.CLOSED;
        this.decision = decision;
        this.closingMessage = closingMessage;
        this.closedAt = LocalDateTime.now();
    }

    public void delete() {
        this.deletedAt = LocalDateTime.now();
    }

    public boolean isClosed() {
        return status == AskStatus.CLOSED;
    }

    /** 마감 시간이 지났는지 (투표 가능 여부 판단용) */
    public boolean isExpired(LocalDateTime now) {
        return !now.isBefore(deadlineAt);
    }

    public boolean isAuthor(Long memberId) {
        return author.getId().equals(memberId);
    }
}
