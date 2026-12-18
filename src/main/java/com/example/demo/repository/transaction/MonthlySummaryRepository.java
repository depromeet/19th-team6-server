package com.example.demo.repository.transaction;

import com.example.demo.entity.transaction.MonthlySummary;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MonthlySummaryRepository extends JpaRepository<MonthlySummary, Long> {

    /** @param month 해당 월 1일 */
    Optional<MonthlySummary> findByMemberIdAndMonth(Long memberId, LocalDate month);

    boolean existsByMemberIdAndMonth(Long memberId, LocalDate month);

    /** month 이전 중 가장 최근 달 (새 달 생성 시 목표 복사용) */
    Optional<MonthlySummary> findFirstByMemberIdAndMonthBeforeOrderByMonthDesc(Long memberId, LocalDate month);

    /**
     * 동시 요청에도 합계가 어긋나지 않도록 DB 에서 원자적으로 더한다. 차감은 음수로 넘긴다.
     *
     * @param month 해당 월 1일
     * @return 갱신된 행 수 (행이 없으면 0)
     */
    @Modifying(flushAutomatically = true)
    @Query("""
            update MonthlySummary m
               set m.totalExpense = m.totalExpense + :expense, m.totalIncome = m.totalIncome + :income,
                   m.updatedAt = :now
             where m.member.id = :memberId and m.month = :month
            """)
    int addAmounts(@Param("memberId") Long memberId,
                   @Param("month") LocalDate month,
                   @Param("expense") long expense,
                   @Param("income") long income,
                   @Param("now") LocalDateTime now);
}
