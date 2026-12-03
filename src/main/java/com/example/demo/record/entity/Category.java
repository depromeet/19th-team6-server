package com.example.demo.record.entity;

import com.example.demo.member.entity.Member;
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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 카테고리. member 가 null 이면 모든 회원이 쓰는 기본 카테고리 (지출 8개 + 수입 4개),
 * 값이 있으면 그 회원이 직접 추가한 카테고리.
 * 회원의 카테고리 목록 = WHERE (member_id IS NULL OR member_id = :memberId) AND type = :type ORDER BY sort_order
 */
@Getter
@Entity
@Table(name = "category")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Category {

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
    private String icon;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private LedgerType type;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    private Category(Member member, String name, String icon, LedgerType type, int sortOrder) {
        this.member = member;
        this.name = name;
        this.icon = icon;
        this.type = type;
        this.sortOrder = sortOrder;
    }

    /** 기본 카테고리 (초기 데이터) */
    public static Category createDefault(String name, String icon, LedgerType type, int sortOrder) {
        return new Category(null, name, icon, type, sortOrder);
    }

    /** 사용자가 "카테고리 추가" 로 만든 카테고리 */
    public static Category createCustom(Member member, String name, String icon, LedgerType type, int sortOrder) {
        if (member == null) {
            throw new IllegalArgumentException("사용자 정의 카테고리는 회원이 필요합니다.");
        }
        return new Category(member, name, icon, type, sortOrder);
    }

    public void changeIcon(String icon) {
        this.icon = icon;
    }

    public void changeSortOrder(int sortOrder) {
        this.sortOrder = sortOrder;
    }

    public boolean isDefault() {
        return member == null;
    }

    /** 기본 카테고리는 누구나, 사용자 카테고리는 만든 회원만 쓸 수 있다. */
    public boolean isUsableBy(Long memberId) {
        return isDefault() || member.getId().equals(memberId);
    }
}
