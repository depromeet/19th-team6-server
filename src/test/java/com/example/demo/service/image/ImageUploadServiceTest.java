package com.example.demo.service.image;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.demo.client.s3.ImageProperties;
import com.example.demo.dto.image.ImageFileRequest;
import com.example.demo.dto.image.ImagePurpose;
import com.example.demo.dto.image.PresignedUrlRequest;
import com.example.demo.dto.image.PresignedUrlResponse;
import com.example.demo.exception.image.ImageErrorCode;
import com.example.demo.global.config.ClockConfig;
import com.example.demo.global.exception.BusinessException;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/** 서명은 네트워크 없이 되므로 고정 자격 증명으로 presigner 를 만든다 (테스트 전용 더미 키). */
class ImageUploadServiceTest {

    private static final long MEMBER_ID = 7L;
    private static final String BASE_URL = "https://cdn.test.example";
    /** UTC 12/24 15:30 = 한국 12/25 00:30 → 키 날짜는 한국 기준 2026/12/25 */
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-24T15:30:00Z"), ClockConfig.SEOUL);

    private final S3Presigner presigner = S3Presigner.builder()
            .region(Region.AP_SOUTHEAST_2)
            .credentialsProvider(StaticCredentialsProvider.create(
                    AwsBasicCredentials.create("AKIATESTONLYDUMMYKEY", "test-only-dummy-secret")))
            .build();

    @AfterEach
    void tearDown() {
        presigner.close();
    }

    @Test
    void 요청_순서대로_발급하고_키는_purpose_멤버_한국날짜_UUID_확장자() {
        ImageUploadService service = service(new ImageProperties("test-bucket", "ap-southeast-2", BASE_URL + "/"));
        LocalDateTime before = LocalDateTime.now(ClockConfig.SEOUL);

        List<PresignedUrlResponse> result = service.createPresignedUrls(MEMBER_ID, new PresignedUrlRequest(
                ImagePurpose.SHOULD_I_BUY, List.of(
                        new ImageFileRequest("image/jpeg", 1000L),
                        new ImageFileRequest("image/png", 2000L),
                        new ImageFileRequest("image/webp", 3000L))));

        assertThat(result).hasSize(3);
        List<String> extensions = List.of("jpg", "png", "webp");
        for (int i = 0; i < 3; i++) {
            PresignedUrlResponse response = result.get(i);
            assertThat(response.imageUrl()).matches(BASE_URL.replace(".", "\\.")
                    + "/should_i_buy/7/2026/12/25/[0-9a-f-]{36}\\." + extensions.get(i));

            String key = response.imageUrl().substring(BASE_URL.length() + 1);
            URI uploadUrl = URI.create(response.uploadUrl());
            assertThat(uploadUrl.getHost()).startsWith("test-bucket.s3.");
            assertThat(uploadUrl.getPath()).isEqualTo("/" + key);

            Map<String, String> query = query(uploadUrl);
            assertThat(query.get("X-Amz-Expires")).isEqualTo("300");
            assertThat(query.get("X-Amz-SignedHeaders").split(";")).contains("content-type", "content-length", "host");

            assertThat(response.expiresAt()).isBetween(before.plusMinutes(5).minusSeconds(2),
                    LocalDateTime.now(ClockConfig.SEOUL).plusMinutes(5).plusSeconds(2));
        }
        assertThat(result).extracting(PresignedUrlResponse::imageUrl).doesNotHaveDuplicates();
    }

    @Test
    void heic_는_heic_확장자로_purpose_는_소문자() {
        ImageUploadService service = service(new ImageProperties("test-bucket", null, BASE_URL));

        List<PresignedUrlResponse> result = service.createPresignedUrls(MEMBER_ID, new PresignedUrlRequest(
                ImagePurpose.CHAT, List.of(new ImageFileRequest("image/heic", 10L * 1024 * 1024))));

        assertThat(result.getFirst().imageUrl()).matches(".*/chat/7/2026/12/25/[0-9a-f-]{36}\\.heic");
    }

    @Test
    void 버킷이나_공개주소가_비어_있으면_503() {
        PresignedUrlRequest request = new PresignedUrlRequest(ImagePurpose.COMMENT,
                List.of(new ImageFileRequest("image/png", 10L)));

        for (ImageProperties properties : List.of(
                new ImageProperties("", "ap-southeast-2", BASE_URL),
                new ImageProperties(null, null, null),
                new ImageProperties("test-bucket", "ap-southeast-2", " "))) {
            assertThatThrownBy(() -> service(properties).createPresignedUrls(MEMBER_ID, request))
                    .isInstanceOf(BusinessException.class)
                    .extracting(e -> ((BusinessException) e).getErrorCode())
                    .isEqualTo(ImageErrorCode.IMAGE_UPLOAD_UNAVAILABLE);
        }
    }

    private ImageUploadService service(ImageProperties properties) {
        return new ImageUploadService(presigner, properties, CLOCK);
    }

    private static Map<String, String> query(URI uri) {
        return Arrays.stream(uri.getQuery().split("&"))
                .map(pair -> pair.split("=", 2))
                .collect(Collectors.toMap(pair -> pair[0], pair -> pair[1]));
    }
}
