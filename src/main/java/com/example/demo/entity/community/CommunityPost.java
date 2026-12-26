package com.example.demo.entity.community;

import com.example.demo.entity.member.Member;
import com.example.demo.global.entity.BaseTimeEntity;
import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLRestriction;

/**
 * 커뮤니티 일반 글. 제목 1~40자, 내용 1~1000자, 사진 0~3장. 삭제는 soft delete (deleted_at).
 * 피드 · 내 글 · 검색은 (created_at, id) 내림차순 커서로 읽는다.
 */
@Getter
@Entity
@Table(
        name = "community_post",
        indexes = {
                @Index(name = "idx_community_post_created", columnList = "created_at, id"),
                @Index(name = "idx_community_post_topic_created", columnList = "topic, created_at, id"),
                @Index(name = "idx_community_post_author_created", columnList = "author_id, created_at, id")
        }
)
@SQLRestriction("deleted_at IS NULL")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CommunityPost extends BaseTimeEntity {

    public static final int MAX_TITLE_LENGTH = 40;
    public static final int MAX_CONTENT_LENGTH = 1000;
    public static final int MAX_IMAGE_COUNT = CommunityImageUrls.MAX_COUNT;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id", nullable = false)
    private Member author;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CommunityTopic topic;

    @Column(nullable = false, length = MAX_TITLE_LENGTH)
    private String title;

    @Column(nullable = false, length = MAX_CONTENT_LENGTH)
    private String content;

    /** 사진 0~3장 */
    @OneToMany(mappedBy = "post", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    private List<CommunityPostImage> images = new ArrayList<>();

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    private CommunityPost(Member author, CommunityTopic topic, String title, String content) {
        this.author = author;
        this.topic = topic;
        this.title = title;
        this.content = content;
    }

    /** @param imageUrls 사진 0~3장 (null 이면 없음) */
    public static CommunityPost create(Member author, CommunityTopic topic, String title, String content,
                                       List<String> imageUrls) {
        List<String> urls = validate(topic, title, content, imageUrls);
        CommunityPost post = new CommunityPost(author, topic, title, content);
        post.replaceImages(urls);
        return post;
    }

    /** 수정 후의 전체 값으로 바꾼다. 사진은 통째로 교체한다. */
    public void update(CommunityTopic topic, String title, String content, List<String> imageUrls) {
        List<String> urls = validate(topic, title, content, imageUrls);
        this.topic = topic;
        this.title = title;
        this.content = content;
        if (!imageUrls().equals(urls)) {
            images.clear();
            replaceImages(urls);
        }
    }

    /** now 는 Clock(Asia/Seoul) 기준 시각 */
    public void delete(LocalDateTime now) {
        this.deletedAt = Objects.requireNonNull(now);
    }

    public boolean isAuthor(Long memberId) {
        return author.getId().equals(memberId);
    }

    public List<String> imageUrls() {
        return images.stream().map(CommunityPostImage::getImageUrl).toList();
    }

    private void replaceImages(List<String> urls) {
        for (int i = 0; i < urls.size(); i++) {
            images.add(new CommunityPostImage(this, urls.get(i), i));
        }
    }

    private static List<String> validate(CommunityTopic topic, String title, String content, List<String> imageUrls) {
        Objects.requireNonNull(topic, "주제는 필수입니다.");
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("제목을 입력해 주세요.");
        }
        if (CommunityImageUrls.lengthOf(title) > MAX_TITLE_LENGTH) {
            throw new IllegalArgumentException("제목은 최대 " + MAX_TITLE_LENGTH + "자까지 입력할 수 있어요.");
        }
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("내용을 입력해 주세요.");
        }
        if (CommunityImageUrls.lengthOf(content) > MAX_CONTENT_LENGTH) {
            throw new IllegalArgumentException("내용은 최대 " + MAX_CONTENT_LENGTH + "자까지 입력할 수 있어요.");
        }
        return CommunityImageUrls.validate(imageUrls);
    }
}
