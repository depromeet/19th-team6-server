package com.example.demo.service.group.event;

import java.util.Set;

/** 살까말까가 바뀜 (커밋 후 groupIds 마다 SHOULD_I_BUY_UPDATED 로 전달) */
public record ShouldIBuyUpdatedEvent(Long shouldIBuyId, Set<Long> groupIds) {

    public ShouldIBuyUpdatedEvent {
        groupIds = Set.copyOf(groupIds);
    }
}
