package com.example.demo.dto.community;

import com.example.demo.dto.shouldibuy.UrlRules;
import com.example.demo.entity.community.CommunityPost;
import com.example.demo.entity.community.CommunityTopic;
import com.example.demo.global.validation.UploadedImageUrl;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

/** 글 작성 · 수정 공통. 수정도 수정 후의 전체 값을 보낸다 (사진은 통째로 교체). */
public record CommunityPostRequest(
        @Schema(description = "주제: SAVING_TIP(절약 팁) / LEDGER_PROOF(가계부 인증) / LIVING_ALONE(자취 생활) / QUESTION(질문) / FREE(자유)",
                example = "SAVING_TIP")
        @NotNull(message = "주제를 선택해 주세요.")
        CommunityTopic topic,

        @Schema(description = "제목 (1~40자)", example = "편의점 대신 장보기로 한 달 10만 원 아낀 후기")
        @NotBlank(message = "제목을 입력해 주세요.")
        @Size(max = CommunityPost.MAX_TITLE_LENGTH, message = "제목은 최대 40자까지 입력할 수 있어요.")
        String title,

        @Schema(description = "내용 (1~1000자)", example = "주말마다 마트에서 일주일 치 장을 봤어요.")
        @NotBlank(message = "내용을 입력해 주세요.")
        @Size(max = CommunityPost.MAX_CONTENT_LENGTH, message = "내용은 최대 1000자까지 입력할 수 있어요.")
        String content,

        @Schema(description = "사진 URL 0~3장 (사진 업로드 API 로 받은 imageUrl, 500자)", nullable = true)
        @Size(max = CommunityPost.MAX_IMAGE_COUNT, message = "사진은 최대 3장까지 올릴 수 있어요.")
        List<@NotNull(message = "사진 주소가 비어 있습니다.")
             @Size(max = UrlRules.MAX_LENGTH, message = UrlRules.LENGTH_MESSAGE)
             @Pattern(regexp = UrlRules.PATTERN, message = UrlRules.PATTERN_MESSAGE)
             @UploadedImageUrl String> imageUrls
) {

    public List<String> imageUrlsOrEmpty() {
        return imageUrls == null ? List.of() : imageUrls;
    }
}
