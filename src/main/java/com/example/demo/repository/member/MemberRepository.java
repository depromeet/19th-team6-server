package com.example.demo.repository.member;

import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.Provider;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByProviderAndProviderId(Provider provider, String providerId);

    /** DB 정렬 규칙(대소문자 구분 여부)대로 비교한다. 내 행은 빼고 본다. */
    boolean existsByCommunityNicknameAndIdNot(String communityNickname, Long id);

    /** 탈퇴하지 않은 회원인지 (JWT 인증마다 호출) */
    boolean existsByIdAndDeletedAtIsNull(Long id);
}
