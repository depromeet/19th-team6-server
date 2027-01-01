package com.example.demo.repository.member;

import com.example.demo.entity.member.MemberBlock;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * 커뮤니티 차단. 커뮤니티 목록 쿼리는 이 테이블을 not exists 로 직접 걸러서(차단한 사람 = blocker) 쿼리 수가 늘지 않는다.
 */
public interface MemberBlockRepository extends JpaRepository<MemberBlock, Long> {

    boolean existsByBlockerIdAndBlockedId(Long blockerId, Long blockedId);

    @Modifying
    @Query("delete from MemberBlock b where b.blocker.id = :blockerId and b.blocked.id = :blockedId")
    int deleteByBlockerIdAndBlockedId(@Param("blockerId") Long blockerId, @Param("blockedId") Long blockedId);

    /** 내가 차단한 사람 (최근 차단 순, 차단당한 회원 포함) */
    @Query("""
            select b from MemberBlock b join fetch b.blocked
            where b.blocker.id = :blockerId
            order by b.createdAt desc, b.id desc
            """)
    List<MemberBlock> findAllWithBlockedByBlockerId(@Param("blockerId") Long blockerId);

    /** memberIds 중 blocker 가 차단한 사람 */
    @Query("select b.blocked.id from MemberBlock b where b.blocker.id = :blockerId and b.blocked.id in :memberIds")
    Set<Long> findBlockedIdsAmong(@Param("blockerId") Long blockerId, @Param("memberIds") Collection<Long> memberIds);
}
