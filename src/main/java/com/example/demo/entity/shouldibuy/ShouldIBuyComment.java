package com.example.demo.entity.shouldibuy;

import com.example.demo.entity.member.Member;
import com.example.demo.global.entity.BaseCreatedTimeEntity;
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
 * 살까말까 댓글. 한 살까말까의 댓글은 올린 모든 그룹에서 한 목록으로 보인다.
 * <ul>
 *     <li>parent 가 있으면 답글. 화면 깊이는 1단계라 parent 는 항상 최상위 댓글이다. 답글에 단 답글은 그 답글의
 *         최상위 댓글을 parent 로 저장하고, 답한 답글의 작성자를 mentionedMember 로 남긴다 (화면에 "@닉네임").</li>
 *     <li>votedType / votedProduct 는 작성 당시 작성자의 투표 스냅샷 (BUY_OR_NOT 은 votedType, CHOICE 는 votedProduct,
 *         투표 전이거나 작성자 본인이면 둘 다 null). 나중에 투표를 바꿔도 이 값은 그대로다.</li>
 *     <li>글(content)과 사진(0~3장) 중 하나는 있어야 한다.</li>
 * </ul>
 */
@Getter
@Entity
@Table(
        name = "should_i_buy_comment",
        indexes = {
                @Index(name = "idx_comment_should_i_buy_post", columnList = "should_i_buy_post_id, id"),
                @Index(name = "idx_comment_parent", columnList = "parent_id, id")
        }
)
@SQLRestriction("deleted_at IS NULL")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ShouldIBuyComment extends BaseCreatedTimeEntity {

    public static final int MAX_CONTENT_LENGTH = 500;
    public static final int MAX_IMAGE_COUNT = 3;
    public static final int MAX_URL_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "should_i_buy_post_id", nullable = false)
    private ShouldIBuyPost shouldIBuyPost;

    /** 답글이면 부모 댓글 (최상위 댓글만 가능) */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_id")
    private ShouldIBuyComment parent;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    /** 답글에 단 답글이면 답한 답글의 작성자 ("@닉네임"). 최상위 댓글 · 최상위 댓글에 단 답글은 null */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "mentioned_member_id")
    private Member mentionedMember;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private CommentVisibility visibility;

    /** 사진만 있는 댓글은 null */
    @Column(length = MAX_CONTENT_LENGTH)
    private String content;

    /** 작성 당시 투표 (BUY_OR_NOT) */
    @Enumerated(EnumType.STRING)
    @Column(name = "voted_type", length = 10)
    private VoteType votedType;

    /** 작성 당시 투표한 선택지 (CHOICE) */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "voted_product_id")
    private ShouldIBuyProduct votedProduct;

    /** 사진 0~3장 */
    @OneToMany(mappedBy = "comment", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sortOrder ASC")
    private List<ShouldIBuyCommentImage> images = new ArrayList<>();

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    private ShouldIBuyComment(ShouldIBuyPost shouldIBuyPost, ShouldIBuyComment parent, Member member,
                              CommentVisibility visibility, String content, VoteType votedType,
                              ShouldIBuyProduct votedProduct) {
        this.shouldIBuyPost = shouldIBuyPost;
        this.parent = parent;
        this.member = member;
        this.visibility = visibility;
        this.content = content;
        this.votedType = votedType;
        this.votedProduct = votedProduct;
    }

    /**
     * 댓글 / 답글 작성.
     *
     * @param parent       답글이면 부모 댓글, 아니면 null
     * @param votedType    작성자의 현재 투표 (BUY_OR_NOT, 없으면 null)
     * @param votedProduct 작성자의 현재 투표 선택지 (CHOICE, 없으면 null)
     * @param imageUrls    사진 0~3장 (null 이면 없음)
     */
    public static ShouldIBuyComment create(ShouldIBuyPost shouldIBuyPost, ShouldIBuyComment parent, Member member,
                                           String content, CommentVisibility visibility, VoteType votedType,
                                           ShouldIBuyProduct votedProduct, List<String> imageUrls) {
        return create(shouldIBuyPost, parent, null, member, content, visibility, votedType, votedProduct, imageUrls);
    }

    /**
     * 답글에 단 답글까지 포함한 작성.
     *
     * @param parent          답글이면 최상위 댓글 (답글에 단 답글이면 그 답글의 부모), 아니면 null
     * @param mentionedMember 답글에 단 답글이면 답한 답글의 작성자, 아니면 null (parent 가 있어야 한다)
     */
    public static ShouldIBuyComment create(ShouldIBuyPost shouldIBuyPost, ShouldIBuyComment parent,
                                           Member mentionedMember, Member member, String content,
                                           CommentVisibility visibility, VoteType votedType,
                                           ShouldIBuyProduct votedProduct, List<String> imageUrls) {
        Objects.requireNonNull(visibility, "댓글 공개범위는 필수입니다.");
        validateParent(shouldIBuyPost, parent);
        if (mentionedMember != null && parent == null) {
            throw new IllegalArgumentException("답글에만 멘션을 남길 수 있어요.");
        }
        validateVoteSnapshot(shouldIBuyPost, votedType, votedProduct);
        List<String> urls = imageUrls == null ? List.of() : imageUrls;
        String normalized = (content == null || content.isBlank()) ? null : content;
        validateBody(normalized, urls);

        ShouldIBuyComment comment = new ShouldIBuyComment(shouldIBuyPost, parent, member, visibility, normalized,
                votedType, votedProduct);
        comment.mentionedMember = mentionedMember;
        for (int i = 0; i < urls.size(); i++) {
            comment.images.add(new ShouldIBuyCommentImage(comment, urls.get(i), i));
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

    private static void validateParent(ShouldIBuyPost shouldIBuyPost, ShouldIBuyComment parent) {
        if (parent == null) {
            return;
        }
        if (!parent.getShouldIBuyPost().getId().equals(shouldIBuyPost.getId())) {
            throw new IllegalArgumentException("같은 살까말까의 댓글에만 답글을 달 수 있어요.");
        }
        if (parent.isReply()) {
            throw new IllegalArgumentException("답글의 부모는 최상위 댓글이어야 해요.");
        }
    }

    private static void validateVoteSnapshot(ShouldIBuyPost shouldIBuyPost, VoteType votedType,
                                             ShouldIBuyProduct votedProduct) {
        if (votedType != null && shouldIBuyPost.isChoice()) {
            throw new IllegalArgumentException("'뭐 살까' 는 투표한 선택지를 저장합니다.");
        }
        if (votedProduct != null && (!shouldIBuyPost.isChoice() || !votedProduct.belongsTo(shouldIBuyPost))) {
            throw new IllegalArgumentException("이 살까말까의 선택지가 아닙니다.");
        }
    }

    private static void validateBody(String content, List<String> imageUrls) {
        if (content == null && imageUrls.isEmpty()) {
            throw new IllegalArgumentException("댓글 내용이나 사진을 입력해 주세요.");
        }
        if (content != null && content.codePointCount(0, content.length()) > MAX_CONTENT_LENGTH) {
            throw new IllegalArgumentException("댓글은 최대 " + MAX_CONTENT_LENGTH + "자까지 입력할 수 있어요.");
        }
        ImageUrls.validate(imageUrls, MAX_IMAGE_COUNT, MAX_URL_LENGTH);
    }
}
