package com.example.demo.entity.group;

import com.example.demo.entity.record.LedgerRecord;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * "내 소비 공유" 카드(ChatMessage type = RECORD)에 담긴 내역. 카드 하나에 내역이 여러 건 들어간다.
 * PK = (message_id, record_id) 이자 각각 FK (식별 관계). ChatMessage 에서 컬렉션으로 들지 않고 message_id 로 조회한다.
 */
@Getter
@Entity
@Table(name = "chat_message_record")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatMessageRecord {

    @EmbeddedId
    private ChatMessageRecordId id;

    @MapsId("messageId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "message_id")
    private ChatMessage message;

    @MapsId("recordId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "record_id")
    private LedgerRecord record;

    private ChatMessageRecord(ChatMessage message, LedgerRecord record) {
        this.id = new ChatMessageRecordId(message.getId(), record.getId());
        this.message = message;
        this.record = record;
    }

    /** 소비 공유 카드에는 보낸 사람 본인의 내역만 담을 수 있다. */
    public static ChatMessageRecord create(ChatMessage message, LedgerRecord record) {
        if (message.getType() != MessageType.RECORD) {
            throw new IllegalArgumentException("내역은 소비 공유 메시지에만 담을 수 있습니다.");
        }
        if (!record.isOwner(message.getSender().getId())) {
            throw new IllegalArgumentException("내 내역만 공유할 수 있어요.");
        }
        return new ChatMessageRecord(message, record);
    }
}
