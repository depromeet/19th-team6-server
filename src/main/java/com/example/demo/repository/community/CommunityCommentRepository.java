package com.example.demo.repository.community;

import com.example.demo.entity.community.CommunityComment;
import com.example.demo.entity.community.CommunityCommentImage;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CommunityCommentRepository extends JpaRepository<CommunityComment, Long> {

    /**
     * 보는 사람(viewerId) 기준 글별 댓글 수: 답글 포함 (부모가 삭제 · 숨김 · 차단이어도 답글은 보이므로 센다),
     * 삭제된 댓글, 신고가 threshold 건 이상 쌓인 댓글, viewerId 가 차단한 사람의 댓글은 뺀다. 댓글이 없는 글은 결과에 없다.
     */
    @Query("""
            select new com.example.demo.repository.community.CommunityPostCount(c.post.id, count(c))
            from CommunityComment c
            where c.post.id in :postIds and c.deletedAt is null
              and (select count(r) from Report r
                   where r.targetType = com.example.demo.entity.report.ReportTargetType.COMMUNITY_COMMENT
                     and r.targetId = c.id) < :threshold
              and not exists (select 1 from MemberBlock mb
                              where mb.blocker.id = :viewerId and mb.blocked.id = c.member.id)
            group by c.post.id
            """)
    List<CommunityPostCount> countByPostIds(@Param("postIds") Collection<Long> postIds,
                                            @Param("threshold") long threshold,
                                            @Param("viewerId") Long viewerId);

    /** 글의 삭제되지 않은 댓글 · 답글 (오래된 순, 작성자 · 멘션 대상 포함). 삭제된 부모는 결과에 없고 답글의 parent id 로만 남는다. */
    @Query("""
            select c from CommunityComment c join fetch c.member left join fetch c.mentionedMember
            where c.post.id = :postId and c.deletedAt is null
            order by c.id asc
            """)
    List<CommunityComment> findAllByPostId(@Param("postId") Long postId);

    /** 여러 댓글의 사진 (순서대로) */
    @Query("select i from CommunityCommentImage i where i.comment.id in :commentIds order by i.sortOrder asc")
    List<CommunityCommentImage> findImagesByCommentIds(@Param("commentIds") Collection<Long> commentIds);

    /** 삭제되지 않은 댓글 (글 포함). 삭제된 글의 댓글은 빠진다. */
    @Query("""
            select c from CommunityComment c join fetch c.post p join fetch p.author
            where c.id = :id and c.deletedAt is null and p.deletedAt is null
            """)
    Optional<CommunityComment> findWithPostById(@Param("id") Long id);
}
