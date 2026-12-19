package com.example.demo.repository.group;

import com.example.demo.entity.group.ChatMessageTransaction;
import com.example.demo.entity.group.ChatMessageTransactionId;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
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
}
