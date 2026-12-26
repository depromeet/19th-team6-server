package com.example.demo.service.report;

import com.example.demo.entity.report.ReportTargetType;
import com.example.demo.repository.report.ReportRepository;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 신고가 {@link #HIDE_THRESHOLD} 건 이상 쌓인 대상은 작성자 본인이 아닌 사람에게 숨긴다.
 * 커뮤니티 목록 쿼리는 같은 기준을 JPQL 서브쿼리로 직접 건다 (threshold 파라미터로 이 값을 넘긴다).
 */
@Component
@RequiredArgsConstructor
public class ReportVisibility {

    public static final long HIDE_THRESHOLD = 5;

    private final ReportRepository reportRepository;

    /** 작성자가 아닌 viewer 에게 숨겨야 하는지 */
    public boolean isHidden(ReportTargetType targetType, Long targetId, Long authorId, Long viewerId) {
        return !authorId.equals(viewerId)
                && reportRepository.countByTargetTypeAndTargetId(targetType, targetId) >= HIDE_THRESHOLD;
    }

    /** 신고가 기준 이상 쌓인 대상 id (작성자 여부는 호출부가 따진다) */
    public Set<Long> reportedIds(ReportTargetType targetType, Collection<Long> targetIds) {
        if (targetIds.isEmpty()) {
            return Set.of();
        }
        return new HashSet<>(reportRepository.findTargetIdsReportedAtLeast(targetType, targetIds, HIDE_THRESHOLD));
    }
}
