package com.example.demo.repository.shouldibuy;

import com.example.demo.entity.shouldibuy.ShouldIBuyShare;
import com.example.demo.entity.shouldibuy.ShouldIBuyShareId;
import com.example.demo.entity.shouldibuy.ShouldIBuyStatus;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShouldIBuyShareRepository extends JpaRepository<ShouldIBuyShare, ShouldIBuyShareId> {

    /** groupIds 중 투표가 진행 중인(마감 전 · 마감 시간 전) 살까말까가 올라온 그룹 id */
    @Query("""
            select distinct s.group.id
            from ShouldIBuyShare s join s.shouldIBuyPost p
            where s.group.id in :groupIds
              and p.status = :status
              and p.closesAt > :now
              and p.deletedAt is null
            """)
    List<Long> findGroupIdsWithOpenVote(@Param("groupIds") Collection<Long> groupIds,
                                        @Param("status") ShouldIBuyStatus status,
                                        @Param("now") LocalDateTime now);

    default List<Long> findGroupIdsWithOpenVote(Collection<Long> groupIds, LocalDateTime now) {
        return findGroupIdsWithOpenVote(groupIds, ShouldIBuyStatus.OPEN, now);
    }
}
