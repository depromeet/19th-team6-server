package com.example.demo.global.security;

import com.example.demo.repository.member.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 회원 PK 로 한 번 조회한다 (요청마다 1회). 없는 회원도 탈퇴한 것으로 본다. */
@Component
@RequiredArgsConstructor
public class MemberActiveChecker implements ActiveMemberChecker {

    private final MemberRepository memberRepository;

    @Override
    public boolean isActive(Long memberId) {
        return memberRepository.existsByIdAndDeletedAtIsNull(memberId);
    }
}
