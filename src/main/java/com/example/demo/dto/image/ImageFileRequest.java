package com.example.demo.dto.image;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record ImageFileRequest(
        @Schema(description = "사진 형식 (image/jpeg, image/png, image/heic, image/webp). PUT 때 같은 Content-Type 으로 보내야 함",
                example = "image/jpeg")
        @NotNull(message = "사진 형식을 입력해 주세요.")
        @Pattern(regexp = ImageUploadRules.CONTENT_TYPE_PATTERN, message = ImageUploadRules.CONTENT_TYPE_MESSAGE)
        String contentType,

        @Schema(description = "사진 크기 (바이트, 1 ~ 10MB). PUT 때 같은 Content-Length 로 보내야 함", example = "245760")
        @NotNull(message = "사진 크기를 입력해 주세요.")
        @Min(value = 1, message = ImageUploadRules.SIZE_MESSAGE)
        @Max(value = ImageUploadRules.MAX_SIZE_BYTES, message = ImageUploadRules.SIZE_MESSAGE)
        Long size
) {
}
