package com.example.demo.entity.shouldibuy;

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
 * 살까말까 댓글 사진 (댓글당 0~3장). ShouldIBuyComment 가 cascade 로 함께 저장한다.
 */
@Getter
@Entity
@Table(
        name = "should_i_buy_comment_image",
        indexes = @Index(name = "idx_comment_image_comment_order", columnList = "comment_id, sort_order")
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ShouldIBuyCommentImage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "comment_id", nullable = false)
    private ShouldIBuyComment comment;

    @Column(name = "image_url", nullable = false, length = 500)
    private String imageUrl;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    ShouldIBuyCommentImage(ShouldIBuyComment comment, String imageUrl, int sortOrder) {
        this.comment = comment;
        this.imageUrl = imageUrl;
        this.sortOrder = sortOrder;
    }
}
