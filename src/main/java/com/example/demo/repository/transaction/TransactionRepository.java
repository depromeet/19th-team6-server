package com.example.demo.repository.transaction;

import com.example.demo.entity.transaction.Transaction;
import com.example.demo.entity.transaction.TransactionType;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    /** 삭제한 내역은 @SQLRestriction 으로 빠진다. */
    long countByMemberId(Long memberId);

    @EntityGraph(attributePaths = "category")
    List<Transaction> findAllByMemberIdAndDateBetweenOrderByDateDescIdDesc(Long memberId, LocalDate start,
                                                                           LocalDate end);

    /** 월말결산: 기간 내 지출을 카테고리별로 합산 (금액 큰 순) */
    @Query("""
            select new com.example.demo.repository.transaction.CategoryExpenseSum(
                       c.id, c.name, c.iconKey, sum(t.amount))
              from Transaction t join t.category c
             where t.member.id = :memberId and t.type = com.example.demo.entity.transaction.TransactionType.EXPENSE
               and t.date between :start and :end
             group by c.id, c.name, c.iconKey
             order by sum(t.amount) desc, c.id
            """)
    List<CategoryExpenseSum> sumExpenseByCategory(@Param("memberId") Long memberId,
                                                  @Param("start") LocalDate start,
                                                  @Param("end") LocalDate end);

    /** 기간 내 한 타입(지출 / 수입) 합계 */
    @Query("""
            select coalesce(sum(t.amount), 0) from Transaction t
             where t.member.id = :memberId and t.type = :type and t.date between :start and :end
            """)
    long sumAmount(@Param("memberId") Long memberId, @Param("type") TransactionType type,
                   @Param("start") LocalDate start, @Param("end") LocalDate end);

    /** 통계 카테고리 상세: 기간 내 한 카테고리의 날짜별 합계 (날짜 오름차순) */
    @Query("""
            select new com.example.demo.repository.transaction.DateAmountSum(t.date, sum(t.amount))
              from Transaction t
             where t.member.id = :memberId and t.category.id = :categoryId
               and t.date between :start and :end
             group by t.date
             order by t.date
            """)
    List<DateAmountSum> sumAmountByDate(@Param("memberId") Long memberId, @Param("categoryId") Long categoryId,
                                        @Param("start") LocalDate start, @Param("end") LocalDate end);

    @EntityGraph(attributePaths = "category")
    List<Transaction> findAllByMemberIdAndCategoryIdAndDateBetweenOrderByDateDescIdDesc(Long memberId,
                                                                                        Long categoryId,
                                                                                        LocalDate start,
                                                                                        LocalDate end);

    /**
     * 이전 소비내역: 한 카테고리의 내 내역을 (내용, 금액) 별로 합쳐 마지막으로 쓴 순서(날짜 → 등록 순)로 준다.
     * id 는 그 그룹에서 가장 나중에 등록한 내역의 id (같은 날짜면 그게 곧 마지막으로 쓴 내역).
     * 삭제한 내역은 @SQLRestriction 으로 빠진다. 개수는 page 크기로 자른다.
     */
    @Query("""
            select new com.example.demo.repository.transaction.RecentTransactionRow(
                    max(t.id), t.content, t.amount, max(t.date))
              from Transaction t
             where t.member.id = :memberId and t.category.id = :categoryId
             group by t.content, t.amount
             order by max(t.date) desc, max(t.id) desc
            """)
    List<RecentTransactionRow> findRecentByCategory(@Param("memberId") Long memberId,
                                                    @Param("categoryId") Long categoryId, Pageable page);

    /**
     * 카테고리 삭제 시 내역을 같은 타입의 '기타'로 옮긴다. 타입이 같아 요약 금액은 바뀌지 않는다.
     * <p>
     * JPQL 로 연관 엔티티를 SET 하면 Hibernate 가 카테고리 @SQLRestriction 조인이 붙은 MERGE 로 변환해
     * (이미 삭제 표시된 카테고리는 매칭되지 않고, SET 대상도 잘못 렌더링됨) FK 컬럼을 직접 바꾸는 네이티브 쿼리를 쓴다.
     * soft delete 된 내역도 함께 옮긴다.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "update transactions set category_id = :fallbackId where category_id = :categoryId",
            nativeQuery = true)
    int moveCategory(@Param("categoryId") Long categoryId, @Param("fallbackId") Long fallbackId);
}
