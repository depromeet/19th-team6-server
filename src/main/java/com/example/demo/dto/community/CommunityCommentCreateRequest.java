package com.example.demo.dto.community;

import com.example.demo.dto.shouldibuy.UrlRules;
import com.example.demo.global.validation.UploadedImageUrl;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/** 내용과 사진 중 하나는 필수 (둘 다 비면 400). */
public record CommunityCommentCreateRequest(
        @Schema(description = "내용 (선택, 300자)", example = "저도 이렇게 해 볼게요!", nullable = true)
        @Size(max = MAX_CONTENT_LENGTH, message = "댓글은 최대 300자까지 입력할 수 있어요.")
        String content,

        @Schema(description = "사진 URL 0~3장 (사진 업로드 API 로 받은 imageUrl, 500자)", nullable = true)
        @Size(max = UrlRules.MAX_IMAGE_COUNT, message = "사진은 최대 3장까지 올릴 수 있어요.")
        List<@NotNull(message = "사진 주소가 비어 있습니다.")
             @Size(max = UrlRules.MAX_LENGTH, message = UrlRules.LENGTH_MESSAGE)
             @Pattern(regexp = UrlRules.PATTERN, message = UrlRules.PATTERN_MESSAGE)
             @UploadedImageUrl String> imageUrls,

        @Schema(description = "답글이면 답할 댓글 id. 답글 id 를 주면 그 답글의 최상위 댓글 아래에 저장하고 답글 작성자를 mention 으로 남긴다", example = "100", nullable = true)
        Long parentId
) {

    /** API 기준 댓글 길이 (DB 컬럼은 500자) */
    public static final int MAX_CONTENT_LENGTH = 300;

    public List<String> imageUrlsOrEmpty() {
        return imageUrls == null ? List.of() : imageUrls;
    }
}
