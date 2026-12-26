package com.example.demo.controller.member;

import com.example.demo.dto.member.CommunityProfileRequest;
import com.example.demo.dto.member.CommunityProfileResponse;
import com.example.demo.global.response.ApiResponse;
import com.example.demo.global.security.LoginMember;
import com.example.demo.service.member.MemberService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/members/me")
@RequiredArgsConstructor
public class MemberController implements MemberApi {

    private final MemberService memberService;

    @PatchMapping("/community-profile")
    @Override
    public ApiResponse<CommunityProfileResponse> updateCommunityProfile(
            @LoginMember Long memberId, @Valid @RequestBody CommunityProfileRequest request) {
        return ApiResponse.success(memberService.updateCommunityProfile(memberId, request.communityNickname()));
    }
}
