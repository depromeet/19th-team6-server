package com.example.demo.entity.community;

import com.example.demo.entity.member.Member;
import com.example.demo.global.entity.BaseCreatedTimeEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
 * 커뮤니티 글 댓글.
 * <ul>
 *     <li>parent 가 있으면 답글. 화면 깊이는 1단계라 parent 는 항상 최상위 댓글이다. 답글에 단 답글은 그 답글의
 *         최상위 댓글을 parent 로 저장하고, 답한 답글의 작성자를 mentionedMember 로 남긴다 (화면에 "@닉네임").</li>
 *     <li>글(content, 500자)과 사진(0~3장) 중 하나는 있어야 한다.</li>
 *     <li>삭제는 soft delete. 부모가 삭제되면 답글도 목록 · 댓글 수에서 빠진다.</li>
 * </ul>
 */
@Getter
@Entity
@Table(
        name = "community_comment",
        indexes = {
                @Index(name = "idx_community_comment_post", columnList = "post_id, id"),
                @Index(name = "idx_community_comment_parent", columnList = "parent_id, id")
        }
)
@SQLRestriction("deleted_at IS NULL")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CommunityComment extends BaseCreatedTimeEntity {

    public static final int MAX_CONTENT_LENGTH = 500;
    public static final int MAX_IMAGE_COUNT = CommunityImageUrls.MAX_COUNT;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "post_id", nullable = false)
    private CommunityPost post;

    /** 답글이면 부모 댓글 (최상위 댓글만 가능) */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private CommunityComment parent;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    /** 답글에 단 답글이면 답한 답글의 작성자 ("@닉네임"). 최상위 댓글 · 최상위 댓글에 단 답글은 null */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "mentioned_member_id")
    private Member mentionedMember;

    /** 사진만 있는 댓글은 null */
    @Column(length = MAX_CONTENT_LENGTH)
    private String content;

    /** 사진 0~3장 */
    @OneToMany(mappedBy = "comment", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    private List<CommunityCommentImage> images = new ArrayList<>();

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    private CommunityComment(CommunityPost post, CommunityComment parent, Member member, String content) {
        this.post = post;
        this.parent = parent;
        this.member = member;
        this.content = content;
    }

    /**
     * 댓글 / 답글 작성.
     *
     * @param parent    답글이면 부모 댓글, 아니면 null
     * @param imageUrls 사진 0~3장 (null 이면 없음)
     */
    public static CommunityComment create(CommunityPost post, CommunityComment parent, Member member, String content,
                                          List<String> imageUrls) {
        return create(post, parent, null, member, content, imageUrls);
    }

    /**
     * 답글에 단 답글까지 포함한 작성.
     *
     * @param parent          답글이면 최상위 댓글 (답글에 단 답글이면 그 답글의 부모), 아니면 null
     * @param mentionedMember 답글에 단 답글이면 답한 답글의 작성자, 아니면 null (parent 가 있어야 한다)
     */
    public static CommunityComment create(CommunityPost post, CommunityComment parent, Member mentionedMember,
                                          Member member, String content, List<String> imageUrls) {
        validateParent(post, parent);
        if (mentionedMember != null && parent == null) {
            throw new IllegalArgumentException("답글에만 멘션을 남길 수 있어요.");
        }
        List<String> urls = CommunityImageUrls.validate(imageUrls);
        String normalized = (content == null || content.isBlank()) ? null : content;
        if (normalized == null && urls.isEmpty()) {
            throw new IllegalArgumentException("댓글 내용이나 사진을 입력해 주세요.");
        }
        if (normalized != null && CommunityImageUrls.lengthOf(normalized) > MAX_CONTENT_LENGTH) {
            throw new IllegalArgumentException("댓글은 최대 " + MAX_CONTENT_LENGTH + "자까지 입력할 수 있어요.");
        }

        CommunityComment comment = new CommunityComment(post, parent, member, normalized);
        comment.mentionedMember = mentionedMember;
        for (int i = 0; i < urls.size(); i++) {
            comment.images.add(new CommunityCommentImage(comment, urls.get(i), i));
        }
        return comment;
    }

    /** now 는 Clock(Asia/Seoul) 기준 시각 */
    public void delete(LocalDateTime now) {
        this.deletedAt = Objects.requireNonNull(now);
    }

    public boolean isReply() {
        return parent != null;
    }

    public boolean isWriter(Long memberId) {
        return member.getId().equals(memberId);
    }

    private static void validateParent(CommunityPost post, CommunityComment parent) {
        if (parent == null) {
            return;
        }
        if (!parent.getPost().getId().equals(post.getId())) {
            throw new IllegalArgumentException("같은 글의 댓글에만 답글을 달 수 있어요.");
        }
        if (parent.isReply()) {
            throw new IllegalArgumentException("답글의 부모는 최상위 댓글이어야 해요.");
        }
    }
}
