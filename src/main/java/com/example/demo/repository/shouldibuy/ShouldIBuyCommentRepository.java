package com.example.demo.repository.shouldibuy;

import com.example.demo.entity.shouldibuy.ShouldIBuyComment;
import com.example.demo.entity.shouldibuy.ShouldIBuyCommentImage;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShouldIBuyCommentRepository extends JpaRepository<ShouldIBuyComment, Long> {

    /**
     * 글별 댓글 수: 답글 포함, 삭제 제외, 부모가 삭제돼 숨겨진 답글 제외, 공개범위로 가려진 댓글은 포함.
     * 작성자가 탈퇴한 댓글(답글 때문에 남긴 자리표시)은 빼고 그 답글은 센다.
     * 댓글이 없는 글은 결과에 없다. 부모 조건은 fk() 로 FK 컬럼만 본다 (c.parent 경로를 쓰면 부모 inner join 이 생겨
     * 최상위 댓글이 빠진다).
     */
    @Query("""
            select new com.example.demo.repository.shouldibuy.PostCount(c.shouldIBuyPost.id, count(c))
            from ShouldIBuyComment c join c.member m
            where c.shouldIBuyPost.id in :postIds and c.deletedAt is null and m.deletedAt is null
              and (fk(c.parent) is null or exists (select 1 from ShouldIBuyComment pc
                                                  where pc.id = fk(c.parent) and pc.deletedAt is null))
            group by c.shouldIBuyPost.id
            """)
    List<PostCount> countByPostIds(@Param("postIds") Collection<Long> postIds);

    /** 커뮤니티에서 보는 사람(viewerId) 기준 글별 댓글 수: {@link #countByPostIds} 에서 viewerId 가 차단한 사람의 댓글을 더 뺀다. */
    @Query("""
            select new com.example.demo.repository.shouldibuy.PostCount(c.shouldIBuyPost.id, count(c))
            from ShouldIBuyComment c join c.member m
            where c.shouldIBuyPost.id in :postIds and c.deletedAt is null and m.deletedAt is null
              and (fk(c.parent) is null or exists (select 1 from ShouldIBuyComment pc
                                                  where pc.id = fk(c.parent) and pc.deletedAt is null))
              and not exists (select 1 from MemberBlock mb where mb.blocker.id = :viewerId and mb.blocked.id = m.id)
            group by c.shouldIBuyPost.id
            """)
    List<PostCount> countCommunityByPostIds(@Param("postIds") Collection<Long> postIds,
                                            @Param("viewerId") Long viewerId);

    /** 글의 댓글 (오래된 순, 작성자 · 멘션 대상 포함). 삭제된 댓글과, 부모가 삭제돼 숨겨진 답글은 빠진다. */
    @Query("""
            select c from ShouldIBuyComment c join fetch c.member left join fetch c.mentionedMember
            where c.shouldIBuyPost.id = :postId and c.deletedAt is null
              and (fk(c.parent) is null or exists (select 1 from ShouldIBuyComment pc
                                                  where pc.id = fk(c.parent) and pc.deletedAt is null))
            order by c.id asc
            """)
    List<ShouldIBuyComment> findAllVisibleByPostId(@Param("postId") Long postId);

    /** 여러 댓글의 사진 (순서대로) */
    @Query("select i from ShouldIBuyCommentImage i where i.comment.id in :commentIds order by i.sortOrder asc")
    List<ShouldIBuyCommentImage> findImagesByCommentIds(@Param("commentIds") Collection<Long> commentIds);
}
