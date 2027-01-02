package com.example.demo.entity.report;

import com.example.demo.entity.member.Member;
import com.example.demo.global.entity.BaseCreatedTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 신고. 커뮤니티 글 · 댓글, 살까말까 글 · 댓글을 (targetType, targetId) 로 가리킨다 (대상 FK 없음).
 * 같은 회원이 같은 대상을 두 번 신고할 수 없다.
 */
@Getter
@Entity
@Table(
        name = "report",
        uniqueConstraints = @UniqueConstraint(name = "uk_report_reporter_target",
                columnNames = {"reporter_id", "target_type", "target_id"}),
        indexes = @Index(name = "idx_report_target", columnList = "target_type, target_id")
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Report extends BaseCreatedTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reporter_id", nullable = false)
    private Member reporter;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 25)
    private ReportTargetType targetType;

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    /** INAPPROPRIATE_PHOTO(19자) 가 들어가도록 target_type 과 같은 25 */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 25)
    private ReportReason reason;

    private Report(Member reporter, ReportTargetType targetType, Long targetId, ReportReason reason) {
        this.reporter = reporter;
        this.targetType = targetType;
        this.targetId = targetId;
        this.reason = reason;
    }

    public static Report create(Member reporter, ReportTargetType targetType, Long targetId, ReportReason reason) {
        return new Report(reporter,
                Objects.requireNonNull(targetType, "신고 대상 종류는 필수입니다."),
                Objects.requireNonNull(targetId, "신고 대상은 필수입니다."),
                Objects.requireNonNull(reason, "신고 사유는 필수입니다."));
    }
}
