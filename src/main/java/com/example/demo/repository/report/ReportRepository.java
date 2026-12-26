package com.example.demo.repository.report;

import com.example.demo.entity.report.Report;
import com.example.demo.entity.report.ReportTargetType;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReportRepository extends JpaRepository<Report, Long> {

    boolean existsByReporterIdAndTargetTypeAndTargetId(Long reporterId, ReportTargetType targetType, Long targetId);

    long countByTargetTypeAndTargetId(ReportTargetType targetType, Long targetId);

    /** targetIds 중 신고가 threshold 건 이상 쌓인 대상 */
    @Query("""
            select r.targetId from Report r
            where r.targetType = :targetType and r.targetId in :targetIds
            group by r.targetId
            having count(r) >= :threshold
            """)
    List<Long> findTargetIdsReportedAtLeast(@Param("targetType") ReportTargetType targetType,
                                            @Param("targetIds") Collection<Long> targetIds,
                                            @Param("threshold") long threshold);
}
