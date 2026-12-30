package com.example.demo.repository.transaction;

import com.example.demo.entity.transaction.TransactionShare;
import com.example.demo.entity.transaction.TransactionShareId;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TransactionShareRepository extends JpaRepository<TransactionShare, TransactionShareId> {

    /** 내역들이 공유된 그룹 중 memberId 가 지금 속한 그룹만 (나간 그룹은 빠짐). 그룹 id 순. */
    @Query("""
            select new com.example.demo.repository.transaction.SharedGroupRow(
                       ts.id.transactionId, g.id, g.name, g.thumbnailUrl)
              from TransactionShare ts join ts.group g
             where ts.id.transactionId in :transactionIds
               and exists (select 1 from GroupMember gm where gm.group = g and gm.member.id = :memberId)
             order by g.id asc
            """)
    List<SharedGroupRow> findSharedGroupsOfMember(@Param("memberId") Long memberId,
                                                  @Param("transactionIds") Collection<Long> transactionIds);

    @Query("select ts.id.groupId from TransactionShare ts where ts.id.transactionId = :transactionId")
    List<Long> findGroupIdsByTransactionId(@Param("transactionId") Long transactionId);

    /** transactionIds 중 groupId 에 이미 공유된 내역 id */
    @Query("""
            select ts.id.transactionId from TransactionShare ts
             where ts.id.groupId = :groupId and ts.id.transactionId in :transactionIds
            """)
    List<Long> findSharedTransactionIds(@Param("groupId") Long groupId,
                                        @Param("transactionIds") Collection<Long> transactionIds);

    @Modifying
    @Query("delete from TransactionShare ts where ts.id.transactionId = :transactionId and ts.id.groupId in :groupIds")
    void deleteByTransactionIdAndGroupIdIn(@Param("transactionId") Long transactionId,
                                           @Param("groupIds") Collection<Long> groupIds);
}
