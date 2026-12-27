package com.example.demo.repository.group;

import com.example.demo.entity.group.GroupMember;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GroupMemberRepository extends JpaRepository<GroupMember, Long> {

    @Query("select gm.group.id from GroupMember gm where gm.member.id = :memberId")
    List<Long> findGroupIdsByMemberId(@Param("memberId") Long memberId);

    @EntityGraph(attributePaths = "group")
    Optional<GroupMember> findByGroupIdAndMemberId(Long groupId, Long memberId);

    boolean existsByGroupIdAndMemberId(Long groupId, Long memberId);

    /** 방 정보의 멤버 목록 (들어온 순서) */
    @Query("select gm from GroupMember gm join fetch gm.member where gm.group.id = :groupId order by gm.id asc")
    List<GroupMember> findAllWithMemberByGroupId(@Param("groupId") Long groupId);

    /** 내 그룹 목록. 인원 수와 마지막 메시지 id 를 서브쿼리로 함께 가져와 그룹 수만큼 쿼리가 늘지 않게 한다. */
    @Query("""
            select new com.example.demo.repository.group.MyGroupRow(
                g.id, g.name, g.thumbnailUrl, gm.lastReadMessageId,
                (select count(m) from GroupMember m where m.group = g),
                (select max(c.id) from ChatMessage c where c.group = g))
            from GroupMember gm join gm.group g
            where gm.member.id = :memberId
            """)
    List<MyGroupRow> findMyGroups(@Param("memberId") Long memberId);

    /** 그룹의 현재 멤버 id (실시간 전송 대상 확인) */
    @Query("select gm.member.id from GroupMember gm where gm.group.id = :groupId")
    List<Long> findMemberIdsByGroupId(@Param("groupId") Long groupId);

    /** groupIds 중 memberId 가 멤버인 그룹 id */
    @Query("select gm.group.id from GroupMember gm where gm.member.id = :memberId and gm.group.id in :groupIds")
    List<Long> findGroupIdsOfMember(@Param("memberId") Long memberId, @Param("groupIds") Collection<Long> groupIds);
}
