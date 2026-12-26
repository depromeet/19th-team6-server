package com.example.demo.repository.community;

import com.example.demo.entity.community.CommunityComment;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CommunityCommentRepository extends JpaRepository<CommunityComment, Long> {

    /**
     * 글별 댓글 수: 답글 포함, 삭제 제외, 부모가 삭제돼 숨겨진 답글 제외. 댓글이 없는 글은 결과에 없다.
     * 부모 조건은 fk() 로 FK 컬럼만 본다 (c.parent 경로를 쓰면 부모 inner join 이 생겨 최상위 댓글이 빠진다).
     */
    @Query("""
            select new com.example.demo.repository.community.CommunityPostCount(c.post.id, count(c))
            from CommunityComment c
            where c.post.id in :postIds and c.deletedAt is null
              and (fk(c.parent) is null or exists (select 1 from CommunityComment pc
                                                  where pc.id = fk(c.parent) and pc.deletedAt is null))
            group by c.post.id
            """)
    List<CommunityPostCount> countByPostIds(@Param("postIds") Collection<Long> postIds);
}
