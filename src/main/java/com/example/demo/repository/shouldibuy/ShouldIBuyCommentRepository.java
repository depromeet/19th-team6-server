package com.example.demo.repository.shouldibuy;

import com.example.demo.entity.shouldibuy.ShouldIBuyComment;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShouldIBuyCommentRepository extends JpaRepository<ShouldIBuyComment, Long> {

    /** 글별 댓글 수 (답글 포함, 삭제 제외). 댓글이 없는 글은 결과에 없다. */
    @Query("""
            select new com.example.demo.repository.shouldibuy.PostCount(c.shouldIBuyPost.id, count(c))
            from ShouldIBuyComment c
            where c.shouldIBuyPost.id in :postIds and c.deletedAt is null
            group by c.shouldIBuyPost.id
            """)
    List<PostCount> countByPostIds(@Param("postIds") Collection<Long> postIds);
}
