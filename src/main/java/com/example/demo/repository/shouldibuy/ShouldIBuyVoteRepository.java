package com.example.demo.repository.shouldibuy;

import com.example.demo.entity.shouldibuy.ShouldIBuyVote;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShouldIBuyVoteRepository extends JpaRepository<ShouldIBuyVote, Long> {

    Optional<ShouldIBuyVote> findByShouldIBuyPostIdAndMemberId(Long shouldIBuyPostId, Long memberId);

    List<ShouldIBuyVote> findAllByShouldIBuyPostIdInAndMemberId(Collection<Long> shouldIBuyPostIds, Long memberId);

    long countByShouldIBuyPostId(Long shouldIBuyPostId);

    /** 회원이 한 투표 전부 (탈퇴 시 투표 수 캐시를 줄이는 용도). 글 · 상품은 FK 만 읽는다. */
    @Query("""
            select new com.example.demo.repository.shouldibuy.MyVoteRow(v.shouldIBuyPost.id, v.voteType, p.id)
            from ShouldIBuyVote v left join v.product p
            where v.member.id = :memberId
            """)
    List<MyVoteRow> findVoteRowsByMemberId(@Param("memberId") Long memberId);

    List<ShouldIBuyVote> findAllByShouldIBuyPostIdAndMemberIdIn(Long shouldIBuyPostId, Collection<Long> memberIds);
}
