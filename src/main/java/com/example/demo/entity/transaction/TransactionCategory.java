package com.example.demo.entity.transaction;

import com.example.demo.entity.member.Member;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLRestriction;

/**
 * 카테고리. member 가 null 이면 모든 회원이 쓰는 기본 카테고리 (지출 8개 + 수입 5개),
 * 값이 있으면 그 회원이 직접 추가한 카테고리.
 * 회원의 카테고리 목록 = WHERE (member_id IS NULL OR member_id = :memberId) AND type = :type
 *                     ORDER BY fallback, sort_order  ('기타' 는 항상 마지막)
 * <p>
 * 사용자 카테고리를 삭제하면 그 카테고리의 내역 · 즐겨찾기는 같은 타입의 '기타'(fallback)로 옮긴 뒤 소프트 삭제한다.
 * 옮기는 규칙은 {@link #validateReplacementOf(TransactionCategory)}, 대량 이동은 Repository bulk UPDATE 로 처리한다.
 */
@Getter
@Entity
@Table(name = "transaction_category")
@SQLRestriction("deleted_at IS NULL")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TransactionCategory {

    private static final String FALLBACK_NAME = "기타";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** null 이면 기본 카테고리 */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id")
    private Member member;

    /** 식비, 쇼핑 ... */
    @Column(nullable = false, length = 20)
    private String name;

    /** 아이콘 키 */
    @Column(length = 30)
    private String iconKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TransactionType type;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    /** 타입별 '기타' 카테고리 여부. 삭제된 카테고리의 내역이 옮겨 가는 곳 */
    @Column(nullable = false)
    private boolean fallback = false;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    private TransactionCategory(Member member, String name, String iconKey, TransactionType type, int sortOrder,
                                boolean fallback) {
        this.member = member;
        this.name = name;
        this.iconKey = iconKey;
        this.type = type;
        this.sortOrder = sortOrder;
        this.fallback = fallback;
    }

    /** 기본 카테고리 (초기 데이터) */
    public static TransactionCategory createDefault(String name, String iconKey, TransactionType type, int sortOrder) {
        return new TransactionCategory(null, name, iconKey, type, sortOrder, false);
    }

    /** 타입별 '기타' (초기 데이터). 기본 카테고리이면서 삭제된 카테고리의 내역을 받는다. */
    public static TransactionCategory createFallback(String iconKey, TransactionType type, int sortOrder) {
        return new TransactionCategory(null, FALLBACK_NAME, iconKey, type, sortOrder, true);
    }

    /** 사용자가 "카테고리 추가" 로 만든 카테고리 */
    public static TransactionCategory createCustom(Member member, String name, String iconKey, TransactionType type,
                                                   int sortOrder) {
        if (member == null) {
            throw new IllegalArgumentException("사용자 정의 카테고리는 회원이 필요합니다.");
        }
        return new TransactionCategory(member, name, iconKey, type, sortOrder, false);
    }

    public void changeName(String name) {
        this.name = name;
    }

    public void changeIconKey(String iconKey) {
        this.iconKey = iconKey;
    }

    public void changeSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }

    /** 사용자가 만든 카테고리만 삭제할 수 있다. 내역 · 즐겨찾기를 '기타'로 옮긴 뒤 호출한다. */
    public void delete() {
        if (isDefault()) {
            throw new IllegalStateException("기본 카테고리는 삭제할 수 없어요.");
        }
        this.deletedAt = LocalDateTime.now();
    }

    /** 이 카테고리가 original 대신 쓰일 수 있는지: 같은 타입의 '기타' 여야 한다. */
    public void validateReplacementOf(TransactionCategory original) {
        if (!fallback || type != original.getType()) {
            throw new IllegalArgumentException("삭제한 카테고리의 내역은 같은 타입의 '기타'로만 옮길 수 있습니다.");
        }
    }

    public boolean isDefault() {
        return member == null;
    }

    /** 기본 카테고리는 누구나, 사용자 카테고리는 만든 회원만 쓸 수 있다. */
    public boolean isUsableBy(Long memberId) {
        return isDefault() || member.getId().equals(memberId);
    }
}
