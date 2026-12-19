package com.example.demo.dto.shouldibuy;

import java.time.Duration;

/** 투표 기간 (작성 시각 + 기간 = 마감 시간) */
public enum ShouldIBuyDuration {
    WEEK(Duration.ofDays(7)),
    THREE_DAYS(Duration.ofDays(3)),
    H24(Duration.ofHours(24)),
    H12(Duration.ofHours(12)),
    H6(Duration.ofHours(6));

    private final Duration duration;

    ShouldIBuyDuration(Duration duration) {
        this.duration = duration;
    }

    public Duration getDuration() {
        return duration;
    }
}
