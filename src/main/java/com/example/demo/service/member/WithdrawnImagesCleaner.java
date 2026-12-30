package com.example.demo.service.member;

import com.example.demo.client.s3.S3ImageDeleter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** 탈퇴가 커밋된 뒤에만 S3 사진을 지운다 (롤백되면 사진도 남는다). 실패해도 탈퇴 응답에는 영향이 없다. */
@Slf4j
@Component
@RequiredArgsConstructor
public class WithdrawnImagesCleaner {

    private final S3ImageDeleter s3ImageDeleter;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onWithdrawn(WithdrawnImagesEvent event) {
        try {
            s3ImageDeleter.deleteAll(event.keys());
        } catch (RuntimeException e) {
            log.warn("탈퇴 회원 사진 삭제 실패 {}개", event.keys().size(), e);
        }
    }
}
