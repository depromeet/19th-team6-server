package com.example.demo.dto.shouldibuy;

import com.example.demo.entity.shouldibuy.ShouldIBuyDecision;

/** 결정: 샀어요 / 안 샀어요 */
public enum DecisionOutcome {
    BOUGHT(ShouldIBuyDecision.BUY),
    NOT_BOUGHT(ShouldIBuyDecision.NOT_BUY);

    private final ShouldIBuyDecision decision;

    DecisionOutcome(ShouldIBuyDecision decision) {
        this.decision = decision;
    }

    public ShouldIBuyDecision toDecision() {
        return decision;
    }

    public static DecisionOutcome from(ShouldIBuyDecision decision) {
        if (decision == null) {
            return null;
        }
        return decision == ShouldIBuyDecision.BUY ? BOUGHT : NOT_BOUGHT;
    }
}
