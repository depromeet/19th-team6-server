package com.example.demo.dto.community;

import com.example.demo.entity.community.CommunityTopic;
import com.example.demo.entity.shouldibuy.ShouldIBuyType;

/** 피드 탭: 전체 / 살까 말까 / 뭐 살까 / 일반 글 주제별 */
public enum CommunityFeedTab {
    ALL(true, null, true, null),
    SHOULD_I_BUY(false, null, true, ShouldIBuyType.BUY_OR_NOT),
    WHAT_TO_BUY(false, null, true, ShouldIBuyType.CHOICE),
    SAVING_TIP(true, CommunityTopic.SAVING_TIP, false, null),
    LEDGER_PROOF(true, CommunityTopic.LEDGER_PROOF, false, null),
    LIVING_ALONE(true, CommunityTopic.LIVING_ALONE, false, null),
    QUESTION(true, CommunityTopic.QUESTION, false, null),
    FREE(true, CommunityTopic.FREE, false, null);

    private final boolean includesPosts;
    /** null 이면 모든 주제 */
    private final CommunityTopic topic;
    private final boolean includesShouldIBuys;
    /** null 이면 모든 유형 */
    private final ShouldIBuyType shouldIBuyType;

    CommunityFeedTab(boolean includesPosts, CommunityTopic topic, boolean includesShouldIBuys,
                     ShouldIBuyType shouldIBuyType) {
        this.includesPosts = includesPosts;
        this.topic = topic;
        this.includesShouldIBuys = includesShouldIBuys;
        this.shouldIBuyType = shouldIBuyType;
    }

    public boolean includesPosts() {
        return includesPosts;
    }

    public CommunityTopic topic() {
        return topic;
    }

    public boolean includesShouldIBuys() {
        return includesShouldIBuys;
    }

    public ShouldIBuyType shouldIBuyType() {
        return shouldIBuyType;
    }
}
