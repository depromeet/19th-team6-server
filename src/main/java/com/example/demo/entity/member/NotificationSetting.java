package com.example.demo.entity.member;

import com.example.demo.global.entity.BaseTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 회원별 알림 설정 (1회원 1행). 행이 없으면 기본값으로 보고, 처음 바꿀 때 저장한다.
 * 그룹별 알림({@link com.example.demo.entity.group.GroupMember#isNotificationEnabled()})과는 별개다.
 */
@Getter
@Entity
@Table(name = "notification_setting")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NotificationSetting extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false, unique = true)
    private Long memberId;

    /** 내 살까말까 투표 결과 */
    @Column(name = "should_i_buy_result", nullable = false)
    private boolean shouldIBuyResult = true;

    /** 친구의 새 살까말까 */
    @Column(name = "friend_should_i_buy", nullable = false)
    private boolean friendShouldIBuy = true;

    /** 그룹 새 메시지 */
    @Column(name = "group_message", nullable = false)
    private boolean groupMessage = true;

    /** 내 글에 달린 댓글 */
    @Column(name = "comment_on_my_post", nullable = false)
    private boolean commentOnMyPost = false;

    /** 받은 공감 */
    @Column(name = "received_like", nullable = false)
    private boolean receivedLike = true;

    /** 기록 알림 */
    @Column(name = "record_reminder", nullable = false)
    private boolean recordReminder = false;

    /** 월말 결산 */
    @Column(name = "monthly_recap", nullable = false)
    private boolean monthlyRecap = true;

    private NotificationSetting(Long memberId) {
        this.memberId = memberId;
    }

    /** 기본값: 기록 알림 · 내 글 댓글만 꺼져 있고 나머지는 켜져 있다. */
    public static NotificationSetting createDefault(Long memberId) {
        return new NotificationSetting(memberId);
    }

    /** null 인 항목은 그대로 둔다. */
    public void update(Boolean shouldIBuyResult, Boolean friendShouldIBuy, Boolean groupMessage,
                       Boolean commentOnMyPost, Boolean receivedLike, Boolean recordReminder, Boolean monthlyRecap) {
        if (shouldIBuyResult != null) {
            this.shouldIBuyResult = shouldIBuyResult;
        }
        if (friendShouldIBuy != null) {
            this.friendShouldIBuy = friendShouldIBuy;
        }
        if (groupMessage != null) {
            this.groupMessage = groupMessage;
        }
        if (commentOnMyPost != null) {
            this.commentOnMyPost = commentOnMyPost;
        }
        if (receivedLike != null) {
            this.receivedLike = receivedLike;
        }
        if (recordReminder != null) {
            this.recordReminder = recordReminder;
        }
        if (monthlyRecap != null) {
            this.monthlyRecap = monthlyRecap;
        }
    }
}
