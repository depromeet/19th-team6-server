package com.example.demo.repository.shouldibuy;

import com.example.demo.entity.shouldibuy.ShouldIBuyVote;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShouldIBuyVoteRepository extends JpaRepository<ShouldIBuyVote, Long> {

    Optional<ShouldIBuyVote> findByShouldIBuyPostIdAndMemberId(Long shouldIBuyPostId, Long memberId);

    List<ShouldIBuyVote> findAllByShouldIBuyPostIdInAndMemberId(Collection<Long> shouldIBuyPostIds, Long memberId);

    long countByShouldIBuyPostId(Long shouldIBuyPostId);

    List<ShouldIBuyVote> findAllByShouldIBuyPostIdAndMemberIdIn(Long shouldIBuyPostId, Collection<Long> memberIds);
}
