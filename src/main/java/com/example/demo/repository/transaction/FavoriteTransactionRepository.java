package com.example.demo.repository.transaction;

import com.example.demo.entity.transaction.FavoriteTransaction;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface FavoriteTransactionRepository extends JpaRepository<FavoriteTransaction, Long> {

    @EntityGraph(attributePaths = "category")
    List<FavoriteTransaction> findAllByMemberIdOrderBySortOrderAscIdAsc(Long memberId);

    long countByMemberId(Long memberId);

    @Query("select coalesce(max(f.sortOrder), 0) from FavoriteTransaction f where f.member.id = :memberId")
    int findMaxSortOrder(@Param("memberId") Long memberId);

    /** 카테고리 삭제 시 즐겨찾기를 같은 타입의 '기타'로 옮긴다. (네이티브 쿼리 이유는 TransactionRepository#moveCategory 참고) */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "update favorite_transaction set category_id = :fallbackId where category_id = :categoryId",
            nativeQuery = true)
    int moveCategory(@Param("categoryId") Long categoryId, @Param("fallbackId") Long fallbackId);
}
