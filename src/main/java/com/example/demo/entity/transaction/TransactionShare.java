package com.example.demo.entity.transaction;

import com.example.demo.entity.group.GroupRoom;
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
 * 내역을 공개할 채팅방 ("고른 방 멤버에게 이 내역이 보여요"). PK = (transaction_id, group_id) 이자 각각 FK (식별 관계).
 * 행이 없으면 나만 보는 내역이고, "그룹에 공개" 토글을 끄면 그 내역의 행을 모두 지운다.
 */
@Getter
@Entity
@Table(name = "transaction_share")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class TransactionShare {

    @EmbeddedId
    private TransactionShareId id;

    @MapsId("transactionId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transaction_id")
    private Transaction transaction;

    @MapsId("groupId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id")
    private GroupRoom group;

    private TransactionShare(Transaction transaction, GroupRoom group) {
        this.id = new TransactionShareId(transaction.getId(), group.getId());
        this.transaction = transaction;
        this.group = group;
    }

    /** 그룹 멤버인지는 서비스에서 확인한다. */
    public static TransactionShare create(Transaction transaction, GroupRoom group) {
        return new TransactionShare(transaction, group);
    }
}
