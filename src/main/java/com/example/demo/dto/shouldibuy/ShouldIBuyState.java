package com.example.demo.dto.shouldibuy;

import com.example.demo.entity.shouldibuy.ShouldIBuyPost;
import java.time.LocalDateTime;

/** 화면 상태. DECIDING 은 저장하지 않고 closesAt 으로 계산한다. */
public enum ShouldIBuyState {
    /** 투표 중 */
    OPEN,
    /** 마감 시간이 지났고 결정 전 */
    DECIDING,
    /** 결정함 */
    DECIDED;

    public static ShouldIBuyState of(ShouldIBuyPost post, LocalDateTime now) {
        if (post.isClosed()) {
            return DECIDED;
        }
        return post.isExpired(now) ? DECIDING : OPEN;
    }
}
