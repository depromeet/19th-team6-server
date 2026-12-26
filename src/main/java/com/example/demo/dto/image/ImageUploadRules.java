package com.example.demo.dto.image;

import java.time.Duration;
import java.util.Map;

/** presigned URL 발급 규칙 */
public final class ImageUploadRules {

    public static final int MAX_FILE_COUNT = 3;
    public static final long MAX_SIZE_BYTES = 10L * 1024 * 1024;
    public static final Duration EXPIRATION = Duration.ofMinutes(5);

    public static final String CONTENT_TYPE_PATTERN = "^image/(jpeg|png|heic|webp)$";
    public static final String CONTENT_TYPE_MESSAGE = "jpeg, png, heic, webp 사진만 올릴 수 있어요.";
    public static final String SIZE_MESSAGE = "사진은 10MB까지 올릴 수 있어요.";
    public static final String COUNT_MESSAGE = "사진은 1~3장까지 한 번에 올릴 수 있어요.";

    private static final Map<String, String> EXTENSIONS = Map.of(
            "image/jpeg", "jpg",
            "image/png", "png",
            "image/heic", "heic",
            "image/webp", "webp");

    private ImageUploadRules() {
    }

    public static String extension(String contentType) {
        String extension = EXTENSIONS.get(contentType);
        if (extension == null) {
            throw new IllegalArgumentException("지원하지 않는 사진 형식: " + contentType);
        }
        return extension;
    }
}
