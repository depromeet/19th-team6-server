package com.example.demo.dto.image;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record PresignedUrlRequest(
        @Schema(description = "사진을 쓸 곳: SHOULD_I_BUY(살까말까 상품) / COMMENT(댓글) / CHAT(채팅) / COMMUNITY(커뮤니티 글) / PROFILE(프로필 사진)", example = "SHOULD_I_BUY")
        @NotNull(message = "사진을 쓸 곳을 선택해 주세요.")
        ImagePurpose purpose,

        @Schema(description = "올릴 사진 1~3장 (응답은 이 순서대로)")
        @NotNull(message = ImageUploadRules.COUNT_MESSAGE)
        @Size(min = 1, max = ImageUploadRules.MAX_FILE_COUNT, message = ImageUploadRules.COUNT_MESSAGE)
        List<@NotNull(message = "사진 정보가 비어 있습니다.") @Valid ImageFileRequest> files
) {
}
