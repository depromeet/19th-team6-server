package com.example.demo.repository.shouldibuy;

import com.example.demo.entity.shouldibuy.ShouldIBuyDecision;
import com.example.demo.entity.shouldibuy.ShouldIBuyPost;
import com.example.demo.entity.shouldibuy.ShouldIBuyStatus;
import com.example.demo.entity.shouldibuy.ShouldIBuyType;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * "투표 중" = status OPEN 이고 마감 시간 전. 시간이 지났는데 결정 전(DECIDING)은 저장하지 않고 closesAt 으로 판단한다.
 * 삭제된 글은 엔티티의 @SQLRestriction 으로 빠지지만, 조인 경로에서도 확실히 빠지도록 deletedAt 조건을 함께 둔다.
 */
public interface ShouldIBuyPostRepository extends JpaRepository<ShouldIBuyPost, Long> {

    /** 삭제한 글은 @SQLRestriction 으로 빠진다. */
    long countByAuthorId(Long authorId);

    /** 투표 · 취소 · 결정 · 수정 · 삭제는 이 잠금을 잡고 검사한 뒤 처리한다. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from ShouldIBuyPost p where p.id = :id and p.deletedAt is null")
    Optional<ShouldIBuyPost> findByIdForUpdate(@Param("id") Long id);

    @Query("select p from ShouldIBuyPost p join fetch p.author where p.id = :id and p.deletedAt is null")
    Optional<ShouldIBuyPost> findWithAuthorById(@Param("id") Long id);

    /** 내 그룹들에 올라온 남의 글 중 투표 중. 여러 그룹에 올라와도 exists 라 1번만 나온다. */
    @Query("""
            select p from ShouldIBuyPost p join fetch p.author
            where p.author.id <> :memberId and p.deletedAt is null
              and p.status = :open and p.closesAt > :now
              and exists (select 1 from ShouldIBuyShare s, GroupMember gm
                          where s.shouldIBuyPost = p and gm.group = s.group and gm.member.id = :memberId)
            order by p.id desc
            """)
    List<ShouldIBuyPost> findVotingInMyGroups(@Param("memberId") Long memberId,
                                              @Param("open") ShouldIBuyStatus open,
                                              @Param("now") LocalDateTime now);

    @Query("""
            select count(p) from ShouldIBuyPost p
            where p.author.id <> :memberId and p.deletedAt is null
              and p.status = :open and p.closesAt > :now
              and exists (select 1 from ShouldIBuyShare s, GroupMember gm
                          where s.shouldIBuyPost = p and gm.group = s.group and gm.member.id = :memberId)
            """)
    long countVotingInMyGroups(@Param("memberId") Long memberId,
                               @Param("open") ShouldIBuyStatus open,
                               @Param("now") LocalDateTime now);

    @Query("""
            select p from ShouldIBuyPost p join fetch p.author
            where p.author.id = :memberId and p.deletedAt is null
              and p.status = :open and p.closesAt > :now
            order by p.id desc
            """)
    List<ShouldIBuyPost> findMyVoting(@Param("memberId") Long memberId,
                                      @Param("open") ShouldIBuyStatus open,
                                      @Param("now") LocalDateTime now);

    @Query("""
            select count(p) from ShouldIBuyPost p
            where p.author.id = :memberId and p.deletedAt is null
              and p.status = :open and p.closesAt > :now
            """)
    long countMyVoting(@Param("memberId") Long memberId,
                       @Param("open") ShouldIBuyStatus open,
                       @Param("now") LocalDateTime now);

    /** 마감 시간이 지났는데 아직 결정하지 않은 내 글 (오래된 순) */
    @Query("""
            select p from ShouldIBuyPost p join fetch p.author
            where p.author.id = :memberId and p.deletedAt is null
              and p.status = :open and p.closesAt <= :now
            order by p.closesAt asc, p.id asc
            """)
    List<ShouldIBuyPost> findPendingDecisions(@Param("memberId") Long memberId,
                                              @Param("open") ShouldIBuyStatus open,
                                              @Param("now") LocalDateTime now);

    /** 홈 결과 배너: 마감 시간이 지났는데 아직 결정하지 않은 내 글 (최근 마감순, pageable 로 개수 제한) */
    @Query("""
            select p from ShouldIBuyPost p
            where p.author.id = :memberId and p.deletedAt is null
              and p.status = :open and p.closesAt <= :now
            order by p.closesAt desc, p.id desc
            """)
    List<ShouldIBuyPost> findRecentPendingDecisions(@Param("memberId") Long memberId,
                                                    @Param("open") ShouldIBuyStatus open,
                                                    @Param("now") LocalDateTime now,
                                                    Pageable pageable);

    /**
     * 통계: 기간 [from, to) 에 결정한 내 글. 결정 시각은 closedAt, 비어 있으면(예전 데이터) closesAt 으로 본다.
     */
    @Query("""
            select p from ShouldIBuyPost p
            where p.author.id = :memberId and p.deletedAt is null and p.decision is not null
              and coalesce(p.closedAt, p.closesAt) >= :from and coalesce(p.closedAt, p.closesAt) < :to
            """)
    List<ShouldIBuyPost> findMyDecidedBetween(@Param("memberId") Long memberId,
                                              @Param("from") LocalDateTime from,
                                              @Param("to") LocalDateTime to);

    /**
     * 그룹에 올라온 글 (최신순). 조건은 플래그로 켠다:
     * decision(BOUGHT / NOT_BOUGHT), openOnly(투표 중), closedOnly(시간 지남 또는 결정됨).
     */
    @Query("""
            select p from ShouldIBuyShare s join s.shouldIBuyPost p join fetch p.author
            where s.group.id = :groupId and p.deletedAt is null
              and (:filterDecision = false or p.decision = :decision)
              and (:openOnly = false or (p.status = :open and p.closesAt > :now))
              and (:closedOnly = false or (p.status <> :open or p.closesAt <= :now))
            order by p.id desc
            """)
    List<ShouldIBuyPost> findInGroup(@Param("groupId") Long groupId,
                                     @Param("filterDecision") boolean filterDecision,
                                     @Param("decision") ShouldIBuyDecision decision,
                                     @Param("openOnly") boolean openOnly,
                                     @Param("closedOnly") boolean closedOnly,
                                     @Param("open") ShouldIBuyStatus open,
                                     @Param("now") LocalDateTime now);

    /**
     * 커뮤니티 피드에 공개된 글 ((created_at, id) 내림차순 커서). filterType 이면 그 유형만.
     * 신고가 threshold 건 이상 쌓인 글은 작성자(viewerId) 본인이 아니면 빠지고, viewerId 가 차단한 사람의 글도 빠진다.
     * 커서 다음 = created_at 이 cursorAt 보다 이르거나, 같으면 id 가 idLimit 보다 작은 글.
     */
    @Query("""
            select p from ShouldIBuyPost p
            where p.communityPublic = true and p.deletedAt is null
              and (:filterType = false or p.type = :type)
              and (p.author.id = :viewerId or (select count(r) from Report r
                    where r.targetType = com.example.demo.entity.report.ReportTargetType.SHOULD_I_BUY
                      and r.targetId = p.id) < :threshold)
              and not exists (select 1 from MemberBlock mb
                              where mb.blocker.id = :viewerId and mb.blocked.id = p.author.id)
              and (p.createdAt < :cursorAt or (p.createdAt = :cursorAt and p.id < :idLimit))
            order by p.createdAt desc, p.id desc
            """)
    List<ShouldIBuyPost> findCommunityFeedPage(@Param("viewerId") Long viewerId,
                                               @Param("threshold") long threshold,
                                               @Param("filterType") boolean filterType,
                                               @Param("type") ShouldIBuyType type,
                                               @Param("cursorAt") LocalDateTime cursorAt,
                                               @Param("idLimit") long idLimit,
                                               Pageable pageable);

    /** 내가 쓴 글 (그룹 · 커뮤니티 공개 모두, (created_at, id) 내림차순 커서) */
    @Query("""
            select p from ShouldIBuyPost p join fetch p.author
            where p.author.id = :authorId and p.deletedAt is null
              and (p.createdAt < :cursorAt or (p.createdAt = :cursorAt and p.id < :idLimit))
            order by p.createdAt desc, p.id desc
            """)
    List<ShouldIBuyPost> findAuthorPage(@Param("authorId") Long authorId,
                                        @Param("cursorAt") LocalDateTime cursorAt,
                                        @Param("idLimit") long idLimit,
                                        Pageable pageable);

    /**
     * 커뮤니티 공개 여부 저장 (엔티티에 변경 메서드가 없어 UPDATE 로 바꾼다).
     * 영속성 컨텍스트를 비우므로 이후에는 다시 조회한다.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update ShouldIBuyPost p set p.communityPublic = :communityPublic where p.id = :id")
    int updateCommunityPublic(@Param("id") Long id, @Param("communityPublic") boolean communityPublic);

    /** 투표 수 캐시 갱신. 호출 전에 Post 를 잠근 상태여야 한다. 영속성 컨텍스트를 비우므로 이후에는 다시 조회한다. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update ShouldIBuyPost p
            set p.voteCount = p.voteCount + :total,
                p.buyCount = p.buyCount + :buy,
                p.notBuyCount = p.notBuyCount + :notBuy
            where p.id = :id
            """)
    int addVoteCounts(@Param("id") Long id, @Param("total") int total, @Param("buy") int buy,
                      @Param("notBuy") int notBuy);
}
