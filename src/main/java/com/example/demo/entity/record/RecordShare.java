package com.example.demo.entity.record;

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
 * 내역을 공개할 채팅방 ("고른 방 멤버에게 이 내역이 보여요"). PK = (record_id, group_id) 이자 각각 FK (식별 관계).
 * 행이 없으면 나만 보는 내역이고, "그룹에 공개" 토글을 끄면 그 내역의 행을 모두 지운다.
 */
@Getter
@Entity
@Table(name = "record_share")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class RecordShare {

    @EmbeddedId
    private RecordShareId id;

    @MapsId("recordId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "record_id")
    private LedgerRecord record;

    @MapsId("groupId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id")
    private GroupRoom group;

    private RecordShare(LedgerRecord record, GroupRoom group) {
        this.id = new RecordShareId(record.getId(), group.getId());
        this.record = record;
        this.group = group;
    }

    /** 그룹 멤버인지는 서비스에서 확인한다. */
    public static RecordShare create(LedgerRecord record, GroupRoom group) {
        return new RecordShare(record, group);
    }
}
