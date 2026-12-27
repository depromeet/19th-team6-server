package com.example.demo.service.member;

import com.example.demo.dto.member.CommunityProfileResponse;
import com.example.demo.dto.member.MyInfoResponse;
import com.example.demo.dto.member.ProfileUpdateRequest;
import com.example.demo.entity.member.Member;
import com.example.demo.exception.member.MemberErrorCode;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.repository.auth.RefreshTokenRepository;
import com.example.demo.repository.member.MemberRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class MemberService {

    private final MemberRepository memberRepository;
    private final RefreshTokenRepository refreshTokenRepository;

    @Transactional(readOnly = true)
    public MyInfoResponse getMyInfo(Long memberId) {
        return MyInfoResponse.from(getMember(memberId));
    }

    /** 닉네임 · 프로필 사진 수정. 형식은 요청 DTO 가 검사한다 (400). 사진이 null 이면 기본 이미지로 돌린다. */
    public MyInfoResponse updateProfile(Long memberId, ProfileUpdateRequest request) {
        Member member = getMember(memberId);
        member.updateProfile(request.nickname(), request.profileImageUrl());
        return MyInfoResponse.from(member);
    }

    /** 저장된 refresh token 을 지운다 (이후 reissue 는 401). 이미 없어도 성공. access token 은 만료될 때까지 유효하다. */
    public void logout(Long memberId) {
        refreshTokenRepository.deleteByMemberId(memberId);
    }

    /**
     * 커뮤니티 닉네임 설정 · 변경. 형식은 요청 DTO 가 검사한다 (400).
     * 다른 회원이 쓰는 닉네임이면 409(M002). 동시에 같은 닉네임을 잡으면 유니크 제약으로 한쪽만 성공하고 나머지는 409.
     */
    public CommunityProfileResponse updateCommunityProfile(Long memberId, String communityNickname) {
        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new BusinessException(MemberErrorCode.MEMBER_NOT_FOUND));
        if (communityNickname.equals(member.getCommunityNickname())) {
            return new CommunityProfileResponse(communityNickname);
        }
        if (memberRepository.existsByCommunityNicknameAndIdNot(communityNickname, memberId)) {
            throw new BusinessException(MemberErrorCode.DUPLICATE_COMMUNITY_NICKNAME);
        }
        member.updateCommunityNickname(communityNickname);
        try {
            memberRepository.flush();
        } catch (DataIntegrityViolationException e) {
            throw new BusinessException(MemberErrorCode.DUPLICATE_COMMUNITY_NICKNAME);
        }
        return new CommunityProfileResponse(member.getCommunityNickname());
    }

    private Member getMember(Long memberId) {
        return memberRepository.findById(memberId)
                .orElseThrow(() -> new BusinessException(MemberErrorCode.MEMBER_NOT_FOUND));
    }
}
