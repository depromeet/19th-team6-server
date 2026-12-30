package com.example.demo.client.s3;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/**
 * image.* 설정. bucket · publicBaseUrl 이 비어 있어도 서버는 기동하고 presigned URL API 만 503 을 준다.
 *
 * @param bucket        사진을 올릴 S3 버킷
 * @param region        버킷 리전
 * @param publicBaseUrl 업로드된 사진의 공개 주소 앞부분 (끝의 / 는 떼고 쓴다). imageUrl = {publicBaseUrl}/{키}
 */
@ConfigurationProperties(prefix = "image")
public record ImageProperties(String bucket, String region, String publicBaseUrl) {

    public static final String DEFAULT_REGION = "ap-southeast-2";

    public ImageProperties {
        bucket = StringUtils.hasText(bucket) ? bucket.trim() : null;
        region = StringUtils.hasText(region) ? region.trim() : DEFAULT_REGION;
        publicBaseUrl = StringUtils.hasText(publicBaseUrl) ? stripTrailingSlash(publicBaseUrl.trim()) : null;
    }

    /** 버킷과 공개 주소가 모두 있어야 presigned URL 을 발급할 수 있다. */
    public boolean uploadEnabled() {
        return bucket != null && publicBaseUrl != null;
    }

    public boolean hasPublicBaseUrl() {
        return publicBaseUrl != null;
    }

    /** 우리 버킷에 올린 사진 주소인지 ({publicBaseUrl}/ 로 시작). */
    public boolean isUploadedImageUrl(String url) {
        return url.startsWith(publicBaseUrl + "/");
    }

    /** 우리 버킷에 올린 사진 주소면 S3 키, 아니면(외부 주소 · 공개 주소 설정 없음) null. */
    public String keyOf(String url) {
        if (publicBaseUrl == null || url == null || !isUploadedImageUrl(url)) {
            return null;
        }
        String key = url.substring(publicBaseUrl.length() + 1);
        return key.isEmpty() ? null : key;
    }

    public String imageUrl(String key) {
        return publicBaseUrl + "/" + key;
    }

    private static String stripTrailingSlash(String url) {
        String result = url;
        while (result.endsWith("/")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }
}
