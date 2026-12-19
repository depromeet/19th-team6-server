package com.example.demo.repository.shouldibuy;

import com.example.demo.entity.group.GroupRoom;
import com.example.demo.entity.shouldibuy.ShouldIBuyShare;
import com.example.demo.entity.shouldibuy.ShouldIBuyShareId;
import com.example.demo.entity.shouldibuy.ShouldIBuyStatus;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShouldIBuyShareRepository extends JpaRepository<ShouldIBuyShare, ShouldIBuyShareId> {

    /** groupIds 중 투표가 진행 중인(마감 전 · 마감 시간 전) 살까말까가 올라온 그룹 id */
    @Query("""
            select distinct s.group.id
            from ShouldIBuyShare s join s.shouldIBuyPost p
            where s.group.id in :groupIds
              and p.status = :status
              and p.closesAt > :now
              and p.deletedAt is null
            """)
    List<Long> findGroupIdsWithOpenVote(@Param("groupIds") Collection<Long> groupIds,
                                        @Param("status") ShouldIBuyStatus status,
                                        @Param("now") LocalDateTime now);

    default List<Long> findGroupIdsWithOpenVote(Collection<Long> groupIds, LocalDateTime now) {
        return findGroupIdsWithOpenVote(groupIds, ShouldIBuyStatus.OPEN, now);
    }

    /** 글이 올라온 그룹 중 하나라도 memberId 가 현재 멤버인지 */
    @Query("""
            select count(s) > 0 from ShouldIBuyShare s, GroupMember gm
            where s.shouldIBuyPost.id = :postId and gm.group = s.group and gm.member.id = :memberId
            """)
    boolean existsMemberAccess(@Param("postId") Long postId, @Param("memberId") Long memberId);

    /** 글이 올라온 그룹 중 작성자와 viewer 가 둘 다 현재 멤버인 그룹 */
    @Query("""
            select g from ShouldIBuyShare s join s.group g
            where s.shouldIBuyPost.id = :postId
              and exists (select 1 from GroupMember a where a.group = g and a.member.id = :authorId)
              and exists (select 1 from GroupMember v where v.group = g and v.member.id = :viewerId)
            order by g.id
            """)
    List<GroupRoom> findSharedGroupsVisibleTo(@Param("postId") Long postId, @Param("authorId") Long authorId,
                                              @Param("viewerId") Long viewerId);

    @EntityGraph(attributePaths = "group")
    List<ShouldIBuyShare> findAllByShouldIBuyPostId(Long shouldIBuyPostId);

    /** 글이 올라온 그룹 id (실시간 SHOULD_I_BUY_UPDATED 대상) */
    @Query("select s.group.id from ShouldIBuyShare s where s.shouldIBuyPost.id = :postId")
    List<Long> findGroupIdsByPostId(@Param("postId") Long postId);

    /** 글이 올라온 그룹 중 memberIds 각자가 현재 속한 그룹 (회원 · 그룹 쌍) */
    @Query("""
            select new com.example.demo.repository.shouldibuy.MemberGroupRow(gm.member.id, g.id, g.name, g.thumbnailUrl)
            from ShouldIBuyShare s join s.group g, GroupMember gm
            where s.shouldIBuyPost.id = :postId and gm.group = g and gm.member.id in :memberIds
            order by g.id
            """)
    List<MemberGroupRow> findMemberGroupsInShares(@Param("postId") Long postId,
                                                  @Param("memberIds") Collection<Long> memberIds);
}
