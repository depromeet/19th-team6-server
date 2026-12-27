package com.example.demo.repository.auth;

import com.example.demo.entity.auth.RefreshToken;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByMemberId(Long memberId);

    /** 로그아웃. 저장된 토큰이 없으면 0을 반환한다. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from RefreshToken r where r.memberId = :memberId")
    int deleteByMemberId(@Param("memberId") Long memberId);

    /**
     * 저장된 해시가 요청 토큰의 해시와 같을 때만 새 토큰으로 교체한다 (조건부 UPDATE 로 원자적 rotation).
     * 동시 요청 중 하나만 1을 반환하고, 나머지는 이미 교체되어 0을 반환한다.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update RefreshToken r
               set r.tokenHash = :newTokenHash, r.expiresAt = :expiresAt, r.updatedAt = :now
             where r.memberId = :memberId and r.tokenHash = :currentTokenHash
            """)
    int rotateIfMatches(@Param("memberId") Long memberId,
                        @Param("currentTokenHash") String currentTokenHash,
                        @Param("newTokenHash") String newTokenHash,
                        @Param("expiresAt") LocalDateTime expiresAt,
                        @Param("now") LocalDateTime now);
}
