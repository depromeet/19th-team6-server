package com.example.demo.repository.transaction;

import com.example.demo.entity.transaction.DailySummary;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DailySummaryRepository extends JpaRepository<DailySummary, Long> {

    Optional<DailySummary> findByMemberIdAndDate(Long memberId, LocalDate date);

    boolean existsByMemberIdAndDate(Long memberId, LocalDate date);

    List<DailySummary> findAllByMemberIdAndDateBetweenOrderByDateAsc(Long memberId, LocalDate start, LocalDate end);

    /** 여러 멤버의 기간 요약 (그룹 서랍 소비내역 / 어제의 소비왕). 멤버 수와 상관없이 1쿼리. */
    @Query("select d from DailySummary d where d.member.id in :memberIds and d.date between :start and :end")
    List<DailySummary> findAllByMemberIdsAndDateBetween(@Param("memberIds") Collection<Long> memberIds,
                                                        @Param("start") LocalDate start,
                                                        @Param("end") LocalDate end);

    /**
     * 동시 요청에도 합계가 어긋나지 않도록 읽고-더하고-쓰지 않고 DB 에서 원자적으로 더한다. 차감은 음수로 넘긴다.
     *
     * @return 갱신된 행 수 (행이 없으면 0)
     */
    @Modifying(flushAutomatically = true)
    @Query("""
            update DailySummary d
               set d.expense = d.expense + :expense, d.income = d.income + :income, d.updatedAt = :now
             where d.member.id = :memberId and d.date = :date
            """)
    int addAmounts(@Param("memberId") Long memberId,
                   @Param("date") LocalDate date,
                   @Param("expense") long expense,
                   @Param("income") long income,
                   @Param("now") LocalDateTime now);
}
