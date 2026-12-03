package com.example.demo.record.entity;

import com.example.demo.global.entity.BaseTimeEntity;
import com.example.demo.member.entity.Member;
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
 * 자주 쓰는 내역 즐겨찾기 (학식 5,500 / 편의점 3,000).
 * 여러 개를 골라 한 번에 기록하는 일괄 생성은 서비스에서 LedgerRecord 를 만들어 처리한다.
 */
@Getter
@Entity
@Table(
        name = "record_favorite",
        indexes = @Index(name = "idx_favorite_member_order", columnList = "member_id, sort_order")
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RecordFavorite extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    /** LedgerRecord.title 과 같은 길이 */
    @Column(nullable = false, length = 50)
    private String title;

    @Column(nullable = false)
    private int amount;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    private RecordFavorite(Member member, Category category, String title, int amount, int sortOrder) {
        this.member = member;
        this.category = category;
        this.title = title;
        this.amount = amount;
        this.sortOrder = sortOrder;
    }

    public static RecordFavorite create(Member member, Category category, String title, int amount, int sortOrder) {
        validateAmount(amount);
        return new RecordFavorite(member, category, title, amount, sortOrder);
    }

    public void update(Category category, String title, int amount) {
        validateAmount(amount);
        this.category = category;
        this.title = title;
        this.amount = amount;
    }

    public void changeSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }

    public boolean isOwner(Long memberId) {
        return member.getId().equals(memberId);
    }

    private static void validateAmount(int amount) {
        if (amount <= 0) {
            throw new IllegalArgumentException("금액은 0보다 커야 합니다.");
        }
    }
}
