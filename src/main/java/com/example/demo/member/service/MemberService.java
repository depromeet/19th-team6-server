package com.example.demo.member.service;

import com.example.demo.global.exception.CustomException;
import com.example.demo.global.exception.ErrorCode;
import com.example.demo.global.security.jwt.JwtProvider;
import com.example.demo.member.dto.GuestTokenResponse;
import com.example.demo.member.dto.MemberMeResponse;
import com.example.demo.member.entity.Member;
import com.example.demo.member.entity.Provider;
import com.example.demo.member.repository.MemberRepository;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class MemberService {

    private static final String GUEST_NICKNAME_PREFIX = "게스트";

    private final MemberRepository memberRepository;
    private final JwtProvider jwtProvider;

    /**
     * deviceId 로 게스트 회원을 찾거나 생성하고 Access Token 을 발급한다.
     * <p>
     * 의도적으로 메서드 단위 트랜잭션을 걸지 않는다. 하나의 트랜잭션 안에서 유니크 제약 위반이 나면
     * rollback-only 가 되어 재조회를 할 수 없으므로, INSERT(saveAndFlush)와 재조회를 각각 별도 트랜잭션으로 수행한다.
     */
    public GuestTokenResponse issueGuestToken(String deviceId) {
        Optional<Member> existing = findGuest(deviceId);
        if (existing.isPresent()) {
            return toResponse(existing.get(), false);
        }

        try {
            Member saved = memberRepository.saveAndFlush(
                    Member.create(Provider.GUEST, deviceId, generateGuestNickname(), null));
            return toResponse(saved, true);
        } catch (DataIntegrityViolationException e) {
            // 같은 deviceId 로 동시에 요청되어 (provider, provider_id) 유니크 제약에 걸린 경우 → 먼저 생성된 회원 사용
            log.info("Guest member already created concurrently. deviceId={}", deviceId);
            Member member = findGuest(deviceId).orElseThrow(() -> e);
            return toResponse(member, false);
        }
    }

    @Transactional(readOnly = true)
    public MemberMeResponse getMe(Long memberId) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new CustomException(ErrorCode.MEMBER_NOT_FOUND));
        return MemberMeResponse.from(member);
    }

    private Optional<Member> findGuest(String deviceId) {
        return memberRepository.findByProviderAndProviderId(Provider.GUEST, deviceId);
    }

    private GuestTokenResponse toResponse(Member member, boolean isNewMember) {
        return new GuestTokenResponse(member.getId(), jwtProvider.createAccessToken(member.getId()), isNewMember);
    }

    private String generateGuestNickname() {
        return GUEST_NICKNAME_PREFIX + String.format("%04d", ThreadLocalRandom.current().nextInt(10_000));
    }
}
