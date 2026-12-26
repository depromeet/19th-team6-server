package com.example.demo.entity.community;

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
 * 커뮤니티 댓글 사진 (댓글당 0~3장). CommunityComment 가 cascade 로 함께 저장한다.
 */
@Getter
@Entity
@Table(
        name = "community_comment_image",
        indexes = @Index(name = "idx_community_comment_image_comment_order", columnList = "comment_id, sort_order")
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CommunityCommentImage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "comment_id", nullable = false)
    private CommunityComment comment;

    @Column(name = "image_url", nullable = false, length = 500)
    private String imageUrl;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    CommunityCommentImage(CommunityComment comment, String imageUrl, int sortOrder) {
        this.comment = comment;
        this.imageUrl = imageUrl;
        this.sortOrder = sortOrder;
    }
}
