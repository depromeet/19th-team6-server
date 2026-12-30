package com.example.demo.client.s3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.Delete;
import software.amazon.awssdk.services.s3.model.DeleteObjectsRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectsResponse;
import software.amazon.awssdk.services.s3.model.ObjectIdentifier;

/**
 * S3 사진을 DeleteObjects 로 지운다 (한 번에 최대 {@link #MAX_KEYS_PER_REQUEST} 개씩).
 * 버킷 설정이 비어 있으면 건너뛰고, 실패해도 예외를 던지지 않고 로그만 남긴다 (사진이 남는 것보다 호출한 쪽이 실패하는 게 더 나쁘다).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class S3ImageDeleter {

    static final int MAX_KEYS_PER_REQUEST = 1000;

    private final S3Client s3Client;
    private final ImageProperties imageProperties;

    public void deleteAll(Collection<String> keys) {
        if (keys == null || keys.isEmpty()) {
            return;
        }
        if (imageProperties.bucket() == null) {
            log.info("S3 버킷 설정이 없어 사진 {}개 삭제를 건너뜀", keys.size());
            return;
        }
        List<String> distinct = keys.stream().distinct().toList();
        for (int from = 0; from < distinct.size(); from += MAX_KEYS_PER_REQUEST) {
            deleteChunk(distinct.subList(from, Math.min(from + MAX_KEYS_PER_REQUEST, distinct.size())));
        }
    }

    private void deleteChunk(List<String> keys) {
        List<ObjectIdentifier> objects = new ArrayList<>(keys.size());
        for (String key : keys) {
            objects.add(ObjectIdentifier.builder().key(key).build());
        }
        try {
            DeleteObjectsResponse response = s3Client.deleteObjects(DeleteObjectsRequest.builder()
                    .bucket(imageProperties.bucket())
                    .delete(Delete.builder().objects(objects).quiet(true).build())
                    .build());
            if (response.hasErrors() && !response.errors().isEmpty()) {
                log.warn("S3 사진 일부 삭제 실패 {}개: {}", response.errors().size(), response.errors());
            }
        } catch (RuntimeException e) {
            log.warn("S3 사진 삭제 실패 {}개", keys.size(), e);
        }
    }
}
