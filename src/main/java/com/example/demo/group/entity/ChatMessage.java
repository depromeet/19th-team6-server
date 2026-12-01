package com.example.demo.group.entity;

import com.example.demo.ask.entity.Ask;
import com.example.demo.global.entity.BaseCreatedTimeEntity;
import com.example.demo.member.entity.Member;
import com.example.demo.record.entity.LedgerRecord;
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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 그룹 채팅. type 에 따라 ask(ASK) 또는 record(RECORD) 를 참조한다.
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
    @Column(nullable = false, length = 10)
    private MessageType type;

    /** 마지막 메시지 미리보기 */
    @Column(length = 1000)
    private String content;

    /** type = ASK */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ask_id")
    private Ask ask;

    /** type = RECORD (내 소비 공유) */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "record_id")
    private LedgerRecord record;

    private ChatMessage(GroupRoom group, Member sender, MessageType type, String content, Ask ask, LedgerRecord record) {
        this.group = group;
        this.sender = sender;
        this.type = type;
        this.content = content;
        this.ask = ask;
        this.record = record;
    }

    public static ChatMessage text(GroupRoom group, Member sender, String content) {
        return new ChatMessage(group, sender, MessageType.TEXT, content, null, null);
    }

    public static ChatMessage shareAsk(GroupRoom group, Member sender, Ask ask) {
        return new ChatMessage(group, sender, MessageType.ASK, ask.getTitle(), ask, null);
    }

    public static ChatMessage shareRecord(GroupRoom group, Member sender, LedgerRecord record) {
        return new ChatMessage(group, sender, MessageType.RECORD, record.getTitle(), null, record);
    }
}
