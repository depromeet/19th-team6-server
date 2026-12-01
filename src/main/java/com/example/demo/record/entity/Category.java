package com.example.demo.record.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "category")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 식비, 쇼핑 ... */
    @Column(nullable = false, length = 20)
    private String name;

    /** 아이콘 키 */
    @Column(length = 30)
    private String icon;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private LedgerType type;

    private Category(String name, String icon, LedgerType type) {
        this.name = name;
        this.icon = icon;
        this.type = type;
    }

    public static Category create(String name, String icon, LedgerType type) {
        return new Category(name, icon, type);
    }
}
