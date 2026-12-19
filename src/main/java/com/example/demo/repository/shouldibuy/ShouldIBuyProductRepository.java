package com.example.demo.repository.shouldibuy;

import com.example.demo.entity.shouldibuy.ShouldIBuyProduct;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShouldIBuyProductRepository extends JpaRepository<ShouldIBuyProduct, Long> {

    /** 여러 글의 상품과 사진을 한 번에 조회한다. */
    @Query("""
            select distinct pr from ShouldIBuyProduct pr left join fetch pr.images
            where pr.shouldIBuyPost.id in :postIds
            """)
    List<ShouldIBuyProduct> findAllWithImagesByPostIdIn(@Param("postIds") Collection<Long> postIds);

    /** 선택지 투표 수 캐시 갱신. 호출 전에 Post 를 잠근 상태여야 한다. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update ShouldIBuyProduct pr set pr.voteCount = pr.voteCount + :delta where pr.id = :id")
    int addVoteCount(@Param("id") Long id, @Param("delta") int delta);
}
