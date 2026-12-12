package com.example.demo.entity.ask;

import com.example.demo.global.entity.BaseCreatedTimeEntity;
import com.example.demo.entity.group.GroupRoom;
import com.example.demo.entity.member.Member;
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
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLRestriction;

/**
 * 살까말까 댓글. 여러 그룹에 올리면 그룹마다 따로 올라가므로, 댓글은 쓴 그룹(group)의 멤버에게만 보인다.
 */
@Getter
@Entity
@Table(
        name = "ask_comment",
        indexes = @Index(name = "idx_comment_ask_group", columnList = "ask_id, group_id, id")
)
@SQLRestriction("deleted_at IS NULL")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AskComment extends BaseCreatedTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ask_id", nullable = false)
    private Ask ask;

    /** 댓글을 쓴 그룹 (이 그룹 멤버에게만 공개) */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id", nullable = false)
    private GroupRoom group;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Column(nullable = false, length = 500)
    private String content;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    private AskComment(Ask ask, GroupRoom group, Member member, String content) {
        this.ask = ask;
        this.group = group;
        this.member = member;
        this.content = content;
    }

    public static AskComment create(Ask ask, GroupRoom group, Member member, String content) {
        return new AskComment(ask, group, member, content);
    }

    public void delete() {
        this.deletedAt = LocalDateTime.now();
    }

    public boolean isWriter(Long memberId) {
        return member.getId().equals(memberId);
    }
}
