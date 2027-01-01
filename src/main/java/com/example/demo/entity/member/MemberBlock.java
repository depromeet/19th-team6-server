package com.example.demo.entity.member;

import com.example.demo.global.entity.BaseCreatedTimeEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 커뮤니티 사용자 차단 (한쪽 방향: blocker 에게만 blocked 의 커뮤니티 글 · 댓글이 안 보인다).
 * 회원당 같은 사람 1번. 차단 목록은 차단한 시각(created_at, id) 내림차순. 해제하면 행을 지운다.
 */
@Getter
@Entity
@Table(
        name = "member_block",
        uniqueConstraints = @UniqueConstraint(name = "uk_member_block_blocker_blocked",
                columnNames = {"blocker_id", "blocked_id"}),
        indexes = {
                @Index(name = "idx_member_block_blocker_created", columnList = "blocker_id, created_at, id"),
                @Index(name = "idx_member_block_blocked", columnList = "blocked_id")
        }
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class MemberBlock extends BaseCreatedTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "blocker_id", nullable = false)
    private Member blocker;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "blocked_id", nullable = false)
    private Member blocked;

    private MemberBlock(Member blocker, Member blocked) {
        this.blocker = blocker;
        this.blocked = blocked;
    }

    /** 자기 자신은 차단할 수 없다 */
    public static MemberBlock create(Member blocker, Member blocked) {
        if (Objects.equals(blocker.getId(), blocked.getId())) {
            throw new IllegalArgumentException("자기 자신은 차단할 수 없습니다.");
        }
        return new MemberBlock(blocker, blocked);
    }
}
