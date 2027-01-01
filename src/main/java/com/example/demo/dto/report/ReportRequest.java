package com.example.demo.dto.report;

import com.example.demo.entity.report.ReportReason;
import com.example.demo.entity.report.ReportTargetType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record ReportRequest(
        @Schema(description = "신고 대상 종류: COMMUNITY_POST / COMMUNITY_COMMENT / SHOULD_I_BUY / SHOULD_I_BUY_COMMENT",
                example = "COMMUNITY_POST")
        @NotNull(message = "신고 대상을 선택해 주세요.")
        ReportTargetType targetType,

        @Schema(description = "신고 대상 id (종류별 글 · 댓글 id)", example = "1")
        @NotNull(message = "신고 대상을 선택해 주세요.")
        Long targetId,

        @Schema(description = """
                사유: AD(광고/홍보) / SPAM(도배/스팸) / ABUSE(욕설/비방) / OBSCENE(음란/선정적) / FALSE_INFO(거짓 정보) /
                PLAGIARISM(사진/글 도용) / PRIVACY(개인정보 노출) / SUSPICIOUS_LINK(의심스러운 링크) /
                INAPPROPRIATE_PHOTO(부적절한 사진) / HARASSMENT(괴롭힘/따돌림) / HATE(혐오/차별) / ETC(기타)""", example = "SPAM")
        @NotNull(message = "신고 사유를 선택해 주세요.")
        ReportReason reason
) {
}
