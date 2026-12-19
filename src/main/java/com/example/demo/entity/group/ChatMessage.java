package com.example.demo.entity.group;

import com.example.demo.entity.shouldibuy.ShouldIBuyPost;
import com.example.demo.global.entity.BaseCreatedTimeEntity;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.transaction.Transaction;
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
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 그룹 채팅. type 에 따라 imageUrl(IMAGE), shouldIBuyPost(SHOULD_I_BUY), recapMonth · recapSavedAmount(MONTHLY_RECAP) 를 채운다.
 * TRANSACTION(내 소비 공유)에 담긴 내역은 ChatMessageTransaction 으로 저장한다 (한 카드에 여러 건).
 * replyTo 는 답장 대상 메시지 ("뭉치의 살까말까에 답장").
 */
@Getter
@Entity
@Table(
        name = "chat_message",
        indexes = @Index(name = "idx_chat_group_id", columnList = "group_id, id")
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatMessage extends BaseCreatedTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id", nullable = false)
    private GroupRoom group;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sender_id", nullable = false)
    private Member sender;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MessageType type;

    /** 마지막 메시지 미리보기 */
    @Column(length = 1000)
    private String content;

    /** type = IMAGE */
    @Column(name = "image_url", length = 500)
    private String imageUrl;

    /** type = SHOULD_I_BUY */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "should_i_buy_post_id")
    private ShouldIBuyPost shouldIBuyPost;

    /** type = MONTHLY_RECAP: 결산한 달 (그 달 1일로 저장) */
    @Column(name = "recap_month")
    private LocalDate recapMonth;

    /** type = MONTHLY_RECAP: 그 달에 아낀 금액 (목표 - 지출, 초과 지출이면 음수) */
    @Column(name = "recap_saved_amount")
    private Long recapSavedAmount;

    /** 답장 대상 메시지 (같은 방) */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reply_to_message_id")
    private ChatMessage replyTo;

    private ChatMessage(GroupRoom group, Member sender, MessageType type, String content, String imageUrl,
                        ShouldIBuyPost shouldIBuyPost, ChatMessage replyTo) {
        this.group = group;
        this.sender = sender;
        this.type = type;
        this.content = content;
        this.imageUrl = imageUrl;
        this.shouldIBuyPost = shouldIBuyPost;
        this.replyTo = replyTo;
    }

    public static ChatMessage text(GroupRoom group, Member sender, String content) {
        return new ChatMessage(group, sender, MessageType.TEXT, content, null, null, null);
    }

    /** 답장. 같은 방의 메시지에만 답장할 수 있다. */
    public static ChatMessage reply(GroupRoom group, Member sender, String content, ChatMessage target) {
        if (target == null || !target.getGroup().getId().equals(group.getId())) {
            throw new IllegalArgumentException("같은 채팅방의 메시지에만 답장할 수 있습니다.");
        }
        return new ChatMessage(group, sender, MessageType.TEXT, content, null, null, target);
    }

    public static ChatMessage image(GroupRoom group, Member sender, String imageUrl) {
        return new ChatMessage(group, sender, MessageType.IMAGE, null, imageUrl, null, null);
    }

    public static ChatMessage shareShouldIBuyPost(GroupRoom group, Member sender, ShouldIBuyPost shouldIBuyPost) {
        return new ChatMessage(group, sender, MessageType.SHOULD_I_BUY, shouldIBuyPost.getTitle(), null, shouldIBuyPost,
                null);
    }

    /** 월말결산 공유 카드 */
    public static ChatMessage shareMonthlyRecap(GroupRoom group, Member sender, YearMonth recapMonth,
                                                long recapSavedAmount) {
        Objects.requireNonNull(recapMonth, "결산한 달은 필수입니다.");
        ChatMessage message = new ChatMessage(group, sender, MessageType.MONTHLY_RECAP, null, null, null, null);
        message.recapMonth = recapMonth.atDay(1);
        message.recapSavedAmount = recapSavedAmount;
        return message;
    }

    /** 시스템: 방 만듦 */
    public static ChatMessage groupCreated(GroupRoom group, Member creator) {
        return new ChatMessage(group, creator, MessageType.GROUP_CREATED, null, null, null, null);
    }

    /** 시스템: 입장 */
    public static ChatMessage memberJoined(GroupRoom group, Member member) {
        return new ChatMessage(group, member, MessageType.MEMBER_JOINED, null, null, null, null);
    }

    /** 시스템: 퇴장 */
    public static ChatMessage memberLeft(GroupRoom group, Member member) {
        return new ChatMessage(group, member, MessageType.MEMBER_LEFT, null, null, null, null);
    }

    /**
     * 내 소비 공유 카드. 메시지를 저장한 뒤 내역마다 ChatMessageTransaction.create(message, transaction) 를 저장한다.
     * 미리보기는 "학식 외 2건".
     */
    public static ChatMessage shareTransactions(GroupRoom group, Member sender, List<Transaction> transactions) {
        if (transactions == null || transactions.isEmpty()) {
            throw new IllegalArgumentException("공유할 내역을 골라 주세요.");
        }
        String preview = transactions.get(0).getContent();
        if (transactions.size() > 1) {
            preview += " 외 " + (transactions.size() - 1) + "건";
        }
        return new ChatMessage(group, sender, MessageType.TRANSACTION, preview, null, null, null);
    }
}
