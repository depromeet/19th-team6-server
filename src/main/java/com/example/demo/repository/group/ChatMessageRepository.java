package com.example.demo.repository.group;

import com.example.demo.entity.group.ChatMessage;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    @EntityGraph(attributePaths = "sender")
    List<ChatMessage> findAllByIdIn(Collection<Long> ids);

    /**
     * 내가 속한 그룹별 안 읽은 메시지 수: 내 lastReadMessageId 이후에 다른 사람이 보낸 메시지.
     * 안 읽은 메시지가 없는 그룹은 결과에 없다.
     */
    @Query("""
            select new com.example.demo.repository.group.GroupCount(c.group.id, count(c))
            from ChatMessage c, GroupMember gm
            where gm.group = c.group
              and gm.member.id = :memberId
              and c.id > coalesce(gm.lastReadMessageId, 0)
              and c.sender.id <> :memberId
            group by c.group.id
            """)
    List<GroupCount> countUnreadByMemberId(@Param("memberId") Long memberId);
}
