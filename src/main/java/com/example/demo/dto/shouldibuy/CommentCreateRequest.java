package com.example.demo.dto.shouldibuy;

import com.example.demo.entity.shouldibuy.CommentVisibility;
import com.example.demo.entity.shouldibuy.ShouldIBuyComment;
import com.example.demo.global.validation.UploadedImageUrl;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/** 글(content)과 사진 중 하나는 필수. */
public record CommentCreateRequest(
        @Schema(description = "내용 (선택, 500자)", example = "사! 후회 안 해", nullable = true)
        @Size(max = ShouldIBuyComment.MAX_CONTENT_LENGTH, message = "댓글은 최대 500자까지 입력할 수 있어요.")
        String content,

        @Schema(description = "사진 URL 0~3장 (사진 업로드 API 로 받은 imageUrl, 500자)")
        @Size(max = UrlRules.MAX_IMAGE_COUNT, message = "사진은 최대 3장까지 올릴 수 있어요.")
        List<@NotNull(message = "사진 주소가 비어 있습니다.")
             @Size(max = UrlRules.MAX_LENGTH, message = UrlRules.LENGTH_MESSAGE)
             @Pattern(regexp = UrlRules.PATTERN, message = UrlRules.PATTERN_MESSAGE)
             @UploadedImageUrl String> imageUrls,

        @Schema(description = "공개범위: ALL(전체) / MEMBERS_ONLY(나와 같은 그룹 멤버와 글 작성자만)", example = "ALL")
        @NotNull(message = "공개범위를 선택해 주세요.")
        CommentVisibility visibility,

        @Schema(description = "답글이면 답할 댓글 id. 답글 id 를 주면 그 답글의 최상위 댓글 아래에 저장하고 답글 작성자를 mention 으로 남긴다", example = "100", nullable = true)
        Long parentId
) {

    public List<String> imageUrlsOrEmpty() {
        return imageUrls == null ? List.of() : imageUrls;
    }
}
