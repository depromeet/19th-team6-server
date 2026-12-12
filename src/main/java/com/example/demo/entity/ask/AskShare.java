package com.example.demo.entity.ask;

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
 * 살까말까를 올린 그룹. PK = (ask_id, group_id) 이자 각각 FK (식별 관계).
 */
@Getter
@Entity
@Table(name = "ask_share")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AskShare {

    @EmbeddedId
    private AskShareId id;

    @MapsId("askId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ask_id")
    private Ask ask;

    @MapsId("groupId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id")
    private GroupRoom group;

    private AskShare(Ask ask, GroupRoom group) {
        this.id = new AskShareId(ask.getId(), group.getId());
        this.ask = ask;
        this.group = group;
    }

    public static AskShare create(Ask ask, GroupRoom group) {
        return new AskShare(ask, group);
    }
}
