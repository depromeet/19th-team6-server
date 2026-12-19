package com.example.demo.repository.transaction;

import com.example.demo.entity.transaction.TransactionCategory;
import com.example.demo.entity.transaction.TransactionType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransactionCategoryRepository extends JpaRepository<TransactionCategory, Long> {

    /** 기본 카테고리 + 이 회원의 카테고리. 타입별로 '기타'(fallback)는 항상 마지막. */
    @Query("""
            select c from TransactionCategory c
             where c.member is null or c.member.id = :memberId
             order by c.type, c.fallback, c.sortOrder, c.id
            """)
    List<TransactionCategory> findAllUsableBy(@Param("memberId") Long memberId);

    /** 타입별 '기타' (기본 카테고리) */
    @Query("select c from TransactionCategory c where c.member is null and c.fallback = true and c.type = :type")
    Optional<TransactionCategory> findFallback(@Param("type") TransactionType type);

    /** 새 사용자 카테고리의 sortOrder 계산용 ('기타' 제외) */
    @Query("""
            select coalesce(max(c.sortOrder), 0) from TransactionCategory c
             where (c.member is null or c.member.id = :memberId) and c.type = :type and c.fallback = false
            """)
    int findMaxSortOrder(@Param("memberId") Long memberId, @Param("type") TransactionType type);

    boolean existsByMemberIsNull();
}
