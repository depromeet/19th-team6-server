package com.example.demo.repository.group;

import com.example.demo.entity.group.ChatMessageTransaction;
import com.example.demo.entity.group.ChatMessageTransactionId;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatMessageTransactionRepository
        extends JpaRepository<ChatMessageTransaction, ChatMessageTransactionId> {

    /**
     * 소비 공유 카드들에 담긴 내역 (조회 시점 값). 내역 · 카테고리는 @SQLRestriction 이 조인에도 적용돼서
     * 삭제된 내역은 결과에 없다. 카드 안 순서는 날짜 → id.
     */
    @Query("""
            select cmt from ChatMessageTransaction cmt
            join fetch cmt.transaction t join fetch t.category
            where cmt.message.id in :messageIds
            order by t.date asc, t.id asc
            """)
    List<ChatMessageTransaction> findAllWithTransactionByMessageIdIn(@Param("messageIds") Collection<Long> messageIds);

    /** 그룹들에 보낸 소비 공유 카드에서 이 내역을 뺀다 (공유 해제). 카드에 남은 내역이 없으면 삭제된 카드로 보인다. */
    @Modifying
    @Query("""
            delete from ChatMessageTransaction cmt
             where cmt.id.transactionId = :transactionId
               and cmt.id.messageId in (select m.id from ChatMessage m where m.group.id in :groupIds)
            """)
    void deleteByTransactionIdAndGroupIdIn(@Param("transactionId") Long transactionId,
                                           @Param("groupIds") Collection<Long> groupIds);
}
