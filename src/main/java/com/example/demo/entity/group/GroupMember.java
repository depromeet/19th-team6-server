package com.example.demo.entity.group;

import com.example.demo.entity.member.Member;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

/**
 * 그룹 멤버 (인원 수 = COUNT).
 */
@Getter
@Entity
@Table(
        name = "group_member",
        uniqueConstraints = @UniqueConstraint(name = "uk_group_member", columnNames = {"group_id", "member_id"})
)
@EntityListeners(AuditingEntityListener.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GroupMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id", nullable = false)
    private GroupRoom group;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    /** 안 읽은 수(1, 99+) 계산용 */
    @Column(name = "last_read_message_id")
    private Long lastReadMessageId;

    /** 채팅방 설정의 알림 받기 */
    @Column(name = "notification_enabled", nullable = false)
    private boolean notificationEnabled = true;

    /** 채팅방 설정의 "일일소비 자동 업데이트". 끄면 이 방의 일일 소비 화면에 내 지출이 올라가지 않는다. */
    @Column(name = "daily_share_enabled", nullable = false)
    private boolean dailyShareEnabled = true;

    @CreatedDate
    @Column(name = "joined_at", updatable = false)
    private LocalDateTime joinedAt;

    private GroupMember(GroupRoom group, Member member) {
        this.group = group;
        this.member = member;
    }

    public static GroupMember create(GroupRoom group, Member member) {
        return new GroupMember(group, member);
    }

    public void changeNotification(boolean enabled) {
        this.notificationEnabled = enabled;
    }

    public void changeDailyShare(boolean enabled) {
        this.dailyShareEnabled = enabled;
    }

    /** 읽음 위치는 앞으로만 이동한다 (늦게 도착한 요청이 되돌리지 않게). */
    public void read(Long messageId) {
        if (lastReadMessageId == null || messageId > lastReadMessageId) {
            this.lastReadMessageId = messageId;
        }
    }
}
