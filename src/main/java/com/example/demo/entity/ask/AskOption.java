package com.example.demo.entity.ask;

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
 * "뭐 살까" 선택지 (A 화이트 / B 블랙). 선택지마다 사진 · 가격 · 링크를 따로 가진다.
 * voteCount 는 투표 수 캐시로, Ask.buyCount 와 같이 Repository 조건부 UPDATE 로 갱신한다.
 */
@Getter
@Entity
@Table(
        name = "ask_option",
        indexes = @Index(name = "idx_option_ask_order", columnList = "ask_id, sort_order")
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AskOption {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ask_id", nullable = false)
    private Ask ask;

    @Column(nullable = false, length = 30)
    private String name;

    @Column(nullable = false)
    private int price;

    @Column(length = 500)
    private String link;

    @Column(name = "image_url", length = 500)
    private String imageUrl;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    /** 이 선택지 투표 수 (캐시) */
    @Column(name = "vote_count", nullable = false)
    private int voteCount = 0;

    private AskOption(Ask ask, String name, int price, String link, String imageUrl, int sortOrder) {
        this.ask = ask;
        this.name = name;
        this.price = price;
        this.link = link;
        this.imageUrl = imageUrl;
        this.sortOrder = sortOrder;
    }

    public static AskOption create(Ask ask, String name, int price, String link, String imageUrl, int sortOrder) {
        if (!ask.isChoice()) {
            throw new IllegalArgumentException("선택지는 '뭐 살까' 에만 추가할 수 있습니다.");
        }
        ask.validateDetailEditable();
        validatePrice(price);
        return new AskOption(ask, name, price, link, imageUrl, sortOrder);
    }

    /** 투표가 시작되면 선택지는 수정할 수 없다. */
    public void update(String name, int price, String link, String imageUrl) {
        ask.validateDetailEditable();
        validatePrice(price);
        this.name = name;
        this.price = price;
        this.link = link;
        this.imageUrl = imageUrl;
    }

    public boolean belongsTo(Ask ask) {
        return this.ask.getId().equals(ask.getId());
    }

    private static void validatePrice(int price) {
        if (price < 0) {
            throw new IllegalArgumentException("가격은 0 이상이어야 합니다.");
        }
    }
}
