package com.example.demo.entity.group;

import com.example.demo.entity.transaction.Transaction;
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
 * "내 소비 공유" 카드(ChatMessage type = TRANSACTION)에 담긴 내역. 카드 하나에 내역이 여러 건 들어간다.
 * PK = (message_id, transaction_id) 이자 각각 FK (식별 관계). ChatMessage 에서 컬렉션으로 들지 않고 message_id 로 조회한다.
 */
@Getter
@Entity
@Table(name = "chat_message_transaction")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatMessageTransaction {

    @EmbeddedId
    private ChatMessageTransactionId id;

    @MapsId("messageId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "message_id")
    private ChatMessage message;

    @MapsId("transactionId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transaction_id")
    private Transaction transaction;

    private ChatMessageTransaction(ChatMessage message, Transaction transaction) {
        this.id = new ChatMessageTransactionId(message.getId(), transaction.getId());
        this.message = message;
        this.transaction = transaction;
    }

    /** 소비 공유 카드에는 보낸 사람 본인의 내역만 담을 수 있다. */
    public static ChatMessageTransaction create(ChatMessage message, Transaction transaction) {
        if (message.getType() != MessageType.TRANSACTION) {
            throw new IllegalArgumentException("내역은 소비 공유 메시지에만 담을 수 있습니다.");
        }
        if (!transaction.isOwner(message.getSender().getId())) {
            throw new IllegalArgumentException("내 내역만 공유할 수 있어요.");
        }
        return new ChatMessageTransaction(message, transaction);
    }
}
