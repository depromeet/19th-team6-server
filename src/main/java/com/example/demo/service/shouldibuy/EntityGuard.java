package com.example.demo.service.shouldibuy;

import com.example.demo.exception.shouldibuy.ShouldIBuyErrorCode;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.exception.CommonErrorCode;
import java.util.function.Supplier;

/** 엔티티 검증 예외가 500 으로 나가지 않도록 바꾼다: 잘못된 값 400(C001), 상태 충돌 409(S012) */
final class EntityGuard {

    private EntityGuard() {
    }

    static <T> T guard(Supplier<T> action) {
        try {
            return action.get();
        } catch (IllegalArgumentException e) {
            throw new BusinessException(CommonErrorCode.INVALID_INPUT_VALUE, e.getMessage());
        } catch (IllegalStateException e) {
            throw new BusinessException(ShouldIBuyErrorCode.INVALID_STATE, e.getMessage());
        }
    }

    static void guard(Runnable action) {
        guard(() -> {
            action.run();
            return null;
        });
    }
}
