package com.example.demo.dto.shouldibuy;

import com.example.demo.entity.shouldibuy.ShouldIBuyPost;
import com.example.demo.entity.shouldibuy.ShouldIBuyType;
import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record ShouldIBuyCreateRequest(
        @Schema(description = "유형: BUY_OR_NOT(살까 말까, 상품 1개) / CHOICE(뭐 살까, 상품 2개)", example = "BUY_OR_NOT")
        @NotNull(message = "유형을 선택해 주세요.")
        ShouldIBuyType type,

        @Schema(description = "제목 (30자)", example = "에어팟 살까 말까")
        @NotBlank(message = "제목을 입력해 주세요.")
        @Size(max = ShouldIBuyPost.MAX_TITLE_LENGTH, message = "제목은 최대 30자까지 입력할 수 있어요.")
        String title,

        @Schema(description = "이유 (선택, 200자)", example = "지금 쓰는 게 고장났어요", nullable = true)
        @Size(max = ShouldIBuyPost.MAX_CONTENT_LENGTH, message = "내용은 최대 200자까지 입력할 수 있어요.")
        String content,

        @Schema(description = "상품 (BUY_OR_NOT 1개, CHOICE 2개 - A, B 순서)")
        @NotEmpty(message = "상품을 입력해 주세요.")
        @Size(max = 2, message = "상품은 최대 2개입니다.")
        List<@Valid @NotNull ShouldIBuyProductRequest> products,

        @Schema(description = "올릴 그룹 id (모두 내가 속한 그룹). community=true 면 비워도 된다", example = "[1, 2]",
                nullable = true)
        List<@NotNull Long> groupIds,

        @Schema(description = "투표 기간", example = "H24")
        @NotNull(message = "투표 기간을 선택해 주세요.")
        ShouldIBuyDuration duration,

        @Schema(description = "커뮤니티에 공개할지 (생략하면 false). 공개하려면 커뮤니티 닉네임이 필요하다", example = "false",
                nullable = true)
        Boolean community
) {

    /** community 없이 그룹에만 올리는 요청 */
    public ShouldIBuyCreateRequest(ShouldIBuyType type, String title, String content,
                                   List<ShouldIBuyProductRequest> products, List<Long> groupIds,
                                   ShouldIBuyDuration duration) {
        this(type, title, content, products, groupIds, duration, null);
    }

    /** 그룹을 하나 이상 고르거나 커뮤니티에 공개해야 한다. */
    @JsonIgnore
    @Schema(hidden = true)
    @AssertTrue(message = "올릴 그룹을 고르거나 커뮤니티에 공개해 주세요.")
    public boolean isPublishTargetSelected() {
        return communityOrFalse() || !groupIdsOrEmpty().isEmpty();
    }

    public boolean communityOrFalse() {
        return Boolean.TRUE.equals(community);
    }

    public List<Long> groupIdsOrEmpty() {
        return groupIds == null ? List.of() : groupIds;
    }
}
