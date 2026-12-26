package com.example.demo.dto.shouldibuy;

import com.example.demo.entity.shouldibuy.ShouldIBuyPost;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * 수정 후의 전체 값을 보낸다 (content · linkUrl · name 이 null 이면 비움). 유형 · 마감 시간은 바꿀 수 없다.
 * 투표가 있으면 상품명 · 가격 · 사진 · 공개 그룹 · 커뮤니티 공개는 기존 값과 같아야 한다 (다르면 409).
 * community 를 생략(null)하면 기존 커뮤니티 공개 여부를 그대로 유지한다.
 */
public record ShouldIBuyUpdateRequest(
        @Schema(description = "제목 (30자)", example = "에어팟 살까 말까")
        @NotBlank(message = "제목을 입력해 주세요.")
        @Size(max = ShouldIBuyPost.MAX_TITLE_LENGTH, message = "제목은 최대 30자까지 입력할 수 있어요.")
        String title,

        @Schema(description = "이유 (null 이면 비움, 200자)", nullable = true)
        @Size(max = ShouldIBuyPost.MAX_CONTENT_LENGTH, message = "내용은 최대 200자까지 입력할 수 있어요.")
        String content,

        @Schema(description = "상품 전체 (productId 로 구분, 기존 상품과 같은 개수)")
        @NotEmpty(message = "상품을 입력해 주세요.")
        List<@Valid @NotNull ShouldIBuyProductUpdateRequest> products,

        @Schema(description = "공개 그룹 id (community=true 면 비워도 된다). 작성자가 나간 그룹의 공유는 그대로 유지",
                example = "[1, 2]", nullable = true)
        List<@NotNull Long> groupIds,

        @Schema(description = "커뮤니티에 공개할지 (생략하면 기존 값 유지)", example = "false", nullable = true)
        Boolean community
) {

    /** community 없이 그룹만 보내는 요청 */
    public ShouldIBuyUpdateRequest(String title, String content, List<ShouldIBuyProductUpdateRequest> products,
                                   List<Long> groupIds) {
        this(title, content, products, groupIds, null);
    }

    /**
     * 그룹을 하나 이상 고르거나 커뮤니티에 공개해야 한다.
     * community 를 생략하면 기존 값에 따라 달라지므로 서비스에서 검사한다.
     */
    @JsonIgnore
    @Schema(hidden = true)
    @AssertTrue(message = "올릴 그룹을 고르거나 커뮤니티에 공개해 주세요.")
    public boolean isPublishTargetSelected() {
        return community == null || community || !groupIdsOrEmpty().isEmpty();
    }

    /** 수정 후의 커뮤니티 공개 여부. 생략하면 기존 값 유지. */
    public boolean communityOr(boolean current) {
        return community == null ? current : community;
    }

    public List<Long> groupIdsOrEmpty() {
        return groupIds == null ? List.of() : groupIds;
    }
}
