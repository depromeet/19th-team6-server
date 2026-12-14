package com.example.demo.entity.shouldibuy;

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
 * 살까말까를 올린 그룹. PK = (should_i_buy_post_id, group_id) 이자 각각 FK (식별 관계).
 */
@Getter
@Entity
@Table(name = "should_i_buy_share")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ShouldIBuyShare {

    @EmbeddedId
    private ShouldIBuyShareId id;

    @MapsId("shouldIBuyPostId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "should_i_buy_post_id")
    private ShouldIBuyPost shouldIBuyPost;

    @MapsId("groupId")
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "group_id")
    private GroupRoom group;

    private ShouldIBuyShare(ShouldIBuyPost shouldIBuyPost, GroupRoom group) {
        this.id = new ShouldIBuyShareId(shouldIBuyPost.getId(), group.getId());
        this.shouldIBuyPost = shouldIBuyPost;
        this.group = group;
    }

    public static ShouldIBuyShare create(ShouldIBuyPost shouldIBuyPost, GroupRoom group) {
        return new ShouldIBuyShare(shouldIBuyPost, group);
    }
}
