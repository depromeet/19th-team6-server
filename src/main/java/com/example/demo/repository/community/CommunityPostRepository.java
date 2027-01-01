package com.example.demo.repository.community;

import com.example.demo.entity.community.CommunityPost;
import com.example.demo.entity.community.CommunityPostImage;
import com.example.demo.entity.community.CommunityTopic;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * 신고가 threshold 건 이상 쌓인 글은 작성자(viewerId) 본인이 아니면 목록에서 빠진다 (내 글 목록은 모두 내 글이라 조건 없음).
 * viewerId 가 차단한 사람의 글도 빠진다 (피드 · 검색 · 내가 댓글 단 글).
 * 목록은 모두 (created_at, id) 내림차순 커서로 읽는다. 커서 다음 = created_at 이 cursorAt 보다 이르거나,
 * 같으면 id 가 idLimit 보다 작은 글. 첫 페이지는 cursorAt 을 아주 먼 미래로 넘긴다.
 * 삭제된 글은 @SQLRestriction 으로 빠지지만 조인 경로에서도 확실히 빠지도록 deletedAt 조건을 함께 둔다.
 */
public interface CommunityPostRepository extends JpaRepository<CommunityPost, Long> {

    @Query("select p from CommunityPost p join fetch p.author where p.id = :id and p.deletedAt is null")
    Optional<CommunityPost> findWithAuthorById(@Param("id") Long id);

    /** 피드의 일반 글. filterTopic 이면 그 주제만. */
    @Query("""
            select p from CommunityPost p
            where p.deletedAt is null
              and (:filterTopic = false or p.topic = :topic)
              and (p.author.id = :viewerId or (select count(r) from Report r
                    where r.targetType = com.example.demo.entity.report.ReportTargetType.COMMUNITY_POST
                      and r.targetId = p.id) < :threshold)
              and not exists (select 1 from MemberBlock mb
                              where mb.blocker.id = :viewerId and mb.blocked.id = p.author.id)
              and (p.createdAt < :cursorAt or (p.createdAt = :cursorAt and p.id < :idLimit))
            order by p.createdAt desc, p.id desc
            """)
    List<CommunityPost> findFeedPage(@Param("viewerId") Long viewerId,
                                     @Param("threshold") long threshold,
                                     @Param("filterTopic") boolean filterTopic,
                                     @Param("topic") CommunityTopic topic,
                                     @Param("cursorAt") LocalDateTime cursorAt,
                                     @Param("idLimit") long idLimit,
                                     Pageable pageable);

    @Query("""
            select p from CommunityPost p
            where p.author.id = :authorId and p.deletedAt is null
              and (p.createdAt < :cursorAt or (p.createdAt = :cursorAt and p.id < :idLimit))
            order by p.createdAt desc, p.id desc
            """)
    List<CommunityPost> findAuthorPage(@Param("authorId") Long authorId,
                                       @Param("cursorAt") LocalDateTime cursorAt,
                                       @Param("idLimit") long idLimit,
                                       Pageable pageable);

    /** 제목 · 내용에 pattern(%검색어%, 소문자, \ 로 이스케이프)이 들어간 글 */
    @Query("""
            select p from CommunityPost p
            where p.deletedAt is null
              and (lower(p.title) like :pattern escape '\\' or lower(p.content) like :pattern escape '\\')
              and (p.author.id = :viewerId or (select count(r) from Report r
                    where r.targetType = com.example.demo.entity.report.ReportTargetType.COMMUNITY_POST
                      and r.targetId = p.id) < :threshold)
              and not exists (select 1 from MemberBlock mb
                              where mb.blocker.id = :viewerId and mb.blocked.id = p.author.id)
              and (p.createdAt < :cursorAt or (p.createdAt = :cursorAt and p.id < :idLimit))
            order by p.createdAt desc, p.id desc
            """)
    List<CommunityPost> searchPage(@Param("viewerId") Long viewerId,
                                   @Param("threshold") long threshold,
                                   @Param("pattern") String pattern,
                                   @Param("cursorAt") LocalDateTime cursorAt,
                                   @Param("idLimit") long idLimit,
                                   Pageable pageable);

    /**
     * 내가 댓글 단 글 (내가 마지막으로 댓글 단 시각 최신순). 삭제한 댓글 · 삭제된 글은 빠진다.
     * 커서 다음 = 마지막 댓글 시각이 cursorAt 보다 이르거나, 같으면 글 id 가 idLimit 보다 작은 글.
     */
    @Query("""
            select new com.example.demo.repository.community.CommentedPostRow(p.id, max(c.createdAt))
            from CommunityComment c join c.post p
            where c.member.id = :viewerId and c.deletedAt is null and p.deletedAt is null
              and (p.author.id = :viewerId or (select count(r) from Report r
                    where r.targetType = com.example.demo.entity.report.ReportTargetType.COMMUNITY_POST
                      and r.targetId = p.id) < :threshold)
              and not exists (select 1 from MemberBlock mb
                              where mb.blocker.id = :viewerId and mb.blocked.id = p.author.id)
            group by p.id
            having max(c.createdAt) < :cursorAt or (max(c.createdAt) = :cursorAt and p.id < :idLimit)
            order by max(c.createdAt) desc, p.id desc
            """)
    List<CommentedPostRow> findCommentedPage(@Param("viewerId") Long viewerId,
                                             @Param("threshold") long threshold,
                                             @Param("cursorAt") LocalDateTime cursorAt,
                                             @Param("idLimit") long idLimit,
                                             Pageable pageable);

    /** 여러 글의 사진 (글별 순서대로) */
    @Query("select i from CommunityPostImage i where i.post.id in :postIds order by i.post.id, i.sortOrder")
    List<CommunityPostImage> findImagesByPostIds(@Param("postIds") Collection<Long> postIds);
}
