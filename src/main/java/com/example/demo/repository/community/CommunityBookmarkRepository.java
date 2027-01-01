package com.example.demo.repository.community;

import com.example.demo.entity.community.CommunityBookmark;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CommunityBookmarkRepository extends JpaRepository<CommunityBookmark, Long> {

    boolean existsByMemberIdAndPostId(Long memberId, Long postId);

    @Modifying
    @Query("delete from CommunityBookmark b where b.member.id = :memberId and b.post.id = :postId")
    int deleteByMemberIdAndPostId(@Param("memberId") Long memberId, @Param("postId") Long postId);

    /**
     * 내 북마크 (북마크한 시각 최신순, 글 포함). 삭제된 글, 신고가 threshold 건 이상 쌓인 남의 글, 내가 차단한 사람의 글은 빠진다.
     * 커서는 북마크의 (created_at, id).
     */
    @Query("""
            select b from CommunityBookmark b join fetch b.post p
            where b.member.id = :memberId and p.deletedAt is null
              and (p.author.id = :memberId or (select count(r) from Report r
                    where r.targetType = com.example.demo.entity.report.ReportTargetType.COMMUNITY_POST
                      and r.targetId = p.id) < :threshold)
              and not exists (select 1 from MemberBlock mb
                              where mb.blocker.id = :memberId and mb.blocked.id = p.author.id)
              and (b.createdAt < :cursorAt or (b.createdAt = :cursorAt and b.id < :idLimit))
            order by b.createdAt desc, b.id desc
            """)
    List<CommunityBookmark> findMemberPage(@Param("memberId") Long memberId,
                                           @Param("threshold") long threshold,
                                           @Param("cursorAt") LocalDateTime cursorAt,
                                           @Param("idLimit") long idLimit,
                                           Pageable pageable);
}
