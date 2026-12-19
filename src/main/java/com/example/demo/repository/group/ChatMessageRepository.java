package com.example.demo.repository.group;

import com.example.demo.entity.group.ChatMessage;
import com.example.demo.entity.group.MessageType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    @EntityGraph(attributePaths = "sender")
    List<ChatMessage> findAllByIdIn(Collection<Long> ids);

    /** 실시간 전송용 단건 (보낸 사람 · 그룹 포함) */
    @EntityGraph(attributePaths = {"sender", "group"})
    Optional<ChatMessage> findWithSenderAndGroupById(Long id);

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

    /** 이 방에서 memberId 가 마지막으로 들어온 시스템 메시지(GROUP_CREATED / MEMBER_JOINED) id. 재가입하면 새 메시지가 기준이 된다. */
    @Query("""
            select max(c.id) from ChatMessage c
            where c.group.id = :groupId and c.sender.id = :memberId and c.type in :types
            """)
    Long findLastJoinMessageId(@Param("groupId") Long groupId, @Param("memberId") Long memberId,
                               @Param("types") Collection<MessageType> types);

    /** 최신 메시지 (id 내림차순). fromId 는 가입 기준 메시지 id (그 이상만 보인다). */
    @Query("""
            select c from ChatMessage c join fetch c.sender
            where c.group.id = :groupId and c.id >= :fromId
            order by c.id desc
            """)
    List<ChatMessage> findLatest(@Param("groupId") Long groupId, @Param("fromId") Long fromId, Pageable pageable);

    /** beforeId 보다 오래된 메시지 (id 내림차순) */
    @Query("""
            select c from ChatMessage c join fetch c.sender
            where c.group.id = :groupId and c.id >= :fromId and c.id < :beforeId
            order by c.id desc
            """)
    List<ChatMessage> findBefore(@Param("groupId") Long groupId, @Param("fromId") Long fromId,
                                 @Param("beforeId") Long beforeId, Pageable pageable);

    /** afterId 이후 메시지 (id 오름차순) */
    @Query("""
            select c from ChatMessage c join fetch c.sender
            where c.group.id = :groupId and c.id >= :fromId and c.id > :afterId
            order by c.id asc
            """)
    List<ChatMessage> findAfter(@Param("groupId") Long groupId, @Param("fromId") Long fromId,
                                @Param("afterId") Long afterId, Pageable pageable);

    /** 한 방의 안 읽은 수: lastReadMessageId 이후에 다른 사람이 보낸 메시지 */
    @Query("""
            select count(c) from ChatMessage c
            where c.group.id = :groupId and c.id > :lastReadMessageId and c.sender.id <> :memberId
            """)
    long countUnreadInGroup(@Param("groupId") Long groupId, @Param("lastReadMessageId") Long lastReadMessageId,
                            @Param("memberId") Long memberId);
}
