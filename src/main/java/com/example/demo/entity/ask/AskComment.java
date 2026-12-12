package com.example.demo.entity.ask;

import com.example.demo.global.entity.BaseCreatedTimeEntity;
import com.example.demo.entity.group.GroupRoom;
import com.example.demo.entity.member.Member;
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
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLRestriction;

/**
 * 살까말까 댓글. 한 살까말까의 댓글은 올린 모든 그룹에서 한 목록으로 보이고, 공개범위로 가린다.
 * <ul>
 *     <li>USER: 사용자가 쓴 댓글. 쓴 그룹(group)이 필수. MEMBERS_ONLY 면 다른 그룹에서는 "비공개"로 보인다.</li>
 *     <li>VOTE_CHANGED: 투표를 바꾸면 남는 시스템 줄. 투표는 그룹과 무관해서 group 은 null, 공개범위는 ALL,
 *         content 는 null (문구는 클라이언트가 member 닉네임으로 조합).</li>
 * </ul>
 */
@Getter
@Entity
@Table(
        name = "ask_comment",
        indexes = @Index(name = "idx_comment_ask", columnList = "ask_id, id")
)
@SQLRestriction("deleted_at IS NULL")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AskComment extends BaseCreatedTimeEntity {

    public static final int MAX_CONTENT_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ask_id", nullable = false)
    private Ask ask;

    /** 댓글을 쓴 그룹. VOTE_CHANGED 는 null */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id")
    private GroupRoom group;

    /** 쓴 사람 (VOTE_CHANGED 는 투표를 바꾼 사람) */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private CommentType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private CommentVisibility visibility;

    /** VOTE_CHANGED 는 null */
    @Column(length = MAX_CONTENT_LENGTH)
    private String content;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    private AskComment(Ask ask, GroupRoom group, Member member, CommentType type, CommentVisibility visibility,
                       String content) {
        this.ask = ask;
        this.group = group;
        this.member = member;
        this.type = type;
        this.visibility = visibility;
        this.content = content;
    }

    /** 사용자 댓글. 그룹 안에서만 쓸 수 있다. */
    public static AskComment create(Ask ask, GroupRoom group, Member member, String content,
                                    CommentVisibility visibility) {
        Objects.requireNonNull(group, "댓글은 그룹 안에서만 쓸 수 있습니다.");
        Objects.requireNonNull(visibility, "댓글 공개범위는 필수입니다.");
        validateContent(content);
        return new AskComment(ask, group, member, CommentType.USER, visibility, content);
    }

    /** 시스템 줄 "OO님이 투표를 바꿨어요". 재투표로 값이 실제로 바뀌었을 때(AskVote.change 가 true) 남긴다. */
    public static AskComment voteChanged(Ask ask, Member member) {
        return new AskComment(ask, null, member, CommentType.VOTE_CHANGED, CommentVisibility.ALL, null);
    }

    public void delete() {
        if (isSystem()) {
            throw new IllegalStateException("시스템 댓글은 삭제할 수 없습니다.");
        }
        this.deletedAt = LocalDateTime.now();
    }

    /**
     * groupId 그룹에서 보는 viewerId 회원에게 내용이 보이는지.
     * 전체 공개 · 내가 쓴 댓글 · 같은 그룹에서 쓴 댓글이면 보이고, 아니면 "비공개"로 표시한다.
     */
    public boolean isVisibleIn(Long groupId, Long viewerId) {
        if (visibility == CommentVisibility.ALL || isWriter(viewerId)) {
            return true;
        }
        return group != null && group.getId().equals(groupId);
    }

    public boolean isSystem() {
        return type != CommentType.USER;
    }

    public boolean isWriter(Long memberId) {
        return member.getId().equals(memberId);
    }

    private static void validateContent(String content) {
        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("댓글 내용을 입력해 주세요.");
        }
        if (content.codePointCount(0, content.length()) > MAX_CONTENT_LENGTH) {
            throw new IllegalArgumentException("댓글은 최대 " + MAX_CONTENT_LENGTH + "자까지 입력할 수 있어요.");
        }
    }
}
