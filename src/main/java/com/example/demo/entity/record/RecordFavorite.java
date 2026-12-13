package com.example.demo.entity.record;

import com.example.demo.global.entity.BaseTimeEntity;
import com.example.demo.entity.member.Member;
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
 * 자주 쓰는 내역 즐겨찾기 (학식 5,500 / 편의점 3,000). 회원당 최대 14개 ("즐겨찾기 10/14").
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

    public static final int MAX_COUNT = 14;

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
    @Column(nullable = false, length = LedgerRecord.MAX_TITLE_LENGTH)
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

    /**
     * @param currentCount 이 회원이 이미 가진 즐겨찾기 수 (서비스에서 COUNT 로 조회)
     */
    public static RecordFavorite create(Member member, Category category, String title, int amount, int sortOrder,
                                        long currentCount) {
        if (currentCount >= MAX_COUNT) {
            throw new IllegalStateException("즐겨찾기는 최대 " + MAX_COUNT + "개까지 추가할 수 있어요.");
        }
        LedgerRecord.validateTitle(title);
        LedgerRecord.validateAmount(amount);
        return new RecordFavorite(member, category, title, amount, sortOrder);
    }

    public void update(Category category, String title, int amount) {
        LedgerRecord.validateTitle(title);
        LedgerRecord.validateAmount(amount);
        this.category = category;
        this.title = title;
        this.amount = amount;
    }

    /** 카테고리 삭제 시 같은 타입의 '기타'로 옮긴다. */
    public void moveCategory(Category fallback) {
        fallback.validateReplacementOf(this.category);
        this.category = fallback;
    }

    public void changeSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }

    public boolean isOwner(Long memberId) {
        return member.getId().equals(memberId);
    }
}
