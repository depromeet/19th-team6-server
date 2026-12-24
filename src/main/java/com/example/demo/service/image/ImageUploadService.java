package com.example.demo.service.image;

import com.example.demo.client.s3.ImageProperties;
import com.example.demo.dto.image.ImageFileRequest;
import com.example.demo.dto.image.ImagePurpose;
import com.example.demo.dto.image.ImageUploadRules;
import com.example.demo.dto.image.PresignedUrlRequest;
import com.example.demo.dto.image.PresignedUrlResponse;
import com.example.demo.exception.image.ImageErrorCode;
import com.example.demo.global.exception.BusinessException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;

@Service
@RequiredArgsConstructor
public class ImageUploadService {

    private static final DateTimeFormatter KEY_DATE = DateTimeFormatter.ofPattern("yyyy/MM/dd");

    private final S3Presigner s3Presigner;
    private final ImageProperties imageProperties;
    private final Clock clock;

    /** 요청 순서대로 PUT presigned URL 을 만든다. Content-Type · Content-Length 가 서명에 들어가 다른 형식 · 크기로는 못 올린다. */
    public List<PresignedUrlResponse> createPresignedUrls(Long memberId, PresignedUrlRequest request) {
        if (!imageProperties.uploadEnabled()) {
            throw new BusinessException(ImageErrorCode.IMAGE_UPLOAD_UNAVAILABLE);
        }
        String datePath = LocalDate.now(clock).format(KEY_DATE);
        return request.files().stream()
                .map(file -> presign(key(request.purpose(), memberId, datePath, file), file))
                .toList();
    }

    private String key(ImagePurpose purpose, Long memberId, String datePath, ImageFileRequest file) {
        return "%s/%d/%s/%s.%s".formatted(purpose.keyPrefix(), memberId, datePath, UUID.randomUUID(),
                ImageUploadRules.extension(file.contentType()));
    }

    private PresignedUrlResponse presign(String key, ImageFileRequest file) {
        PutObjectRequest putObject = PutObjectRequest.builder()
                .bucket(imageProperties.bucket())
                .key(key)
                .contentType(file.contentType())
                .contentLength(file.size())
                .build();
        PresignedPutObjectRequest presigned = s3Presigner.presignPutObject(builder -> builder
                .signatureDuration(ImageUploadRules.EXPIRATION)
                .putObjectRequest(putObject));
        return new PresignedUrlResponse(presigned.url().toString(), imageProperties.imageUrl(key),
                LocalDateTime.ofInstant(presigned.expiration(), clock.getZone()));
    }
}
