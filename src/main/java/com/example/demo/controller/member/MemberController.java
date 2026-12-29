package com.example.demo.controller.member;

import com.example.demo.dto.member.CommunityProfileRequest;
import com.example.demo.dto.member.CommunityProfileResponse;
import com.example.demo.dto.member.MyInfoResponse;
import com.example.demo.dto.member.NotificationSettingsResponse;
import com.example.demo.dto.member.NotificationSettingsUpdateRequest;
import com.example.demo.dto.member.OnboardingRequest;
import com.example.demo.dto.member.ProfileUpdateRequest;
import com.example.demo.dto.member.WithdrawalRequest;
import com.example.demo.dto.member.WithdrawalSummaryResponse;
import com.example.demo.global.response.ApiResponse;
import com.example.demo.global.security.LoginMember;
import com.example.demo.service.member.MemberService;
import com.example.demo.service.member.NotificationSettingService;
import com.example.demo.service.member.WithdrawalService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/members/me")
@RequiredArgsConstructor
public class MemberController implements MemberApi {

    private final MemberService memberService;
    private final NotificationSettingService notificationSettingService;
    private final WithdrawalService withdrawalService;

    @GetMapping
    @Override
    public ApiResponse<MyInfoResponse> getMyInfo(@LoginMember Long memberId) {
        return ApiResponse.success(memberService.getMyInfo(memberId));
    }

    @PostMapping("/onboarding")
    @Override
    public ApiResponse<MyInfoResponse> completeOnboarding(
            @LoginMember Long memberId, @Valid @RequestBody OnboardingRequest request) {
        return ApiResponse.success(memberService.completeOnboarding(memberId, request));
    }

    @PatchMapping("/profile")
    @Override
    public ApiResponse<MyInfoResponse> updateProfile(
            @LoginMember Long memberId, @Valid @RequestBody ProfileUpdateRequest request) {
        return ApiResponse.success(memberService.updateProfile(memberId, request));
    }

    @PostMapping("/logout")
    @Override
    public ApiResponse<Void> logout(@LoginMember Long memberId) {
        memberService.logout(memberId);
        return ApiResponse.success();
    }

    @PatchMapping("/community-profile")
    @Override
    public ApiResponse<CommunityProfileResponse> updateCommunityProfile(
            @LoginMember Long memberId, @Valid @RequestBody CommunityProfileRequest request) {
        return ApiResponse.success(memberService.updateCommunityProfile(memberId, request.communityNickname()));
    }

    @GetMapping("/notification-settings")
    @Override
    public ApiResponse<NotificationSettingsResponse> getNotificationSettings(@LoginMember Long memberId) {
        return ApiResponse.success(notificationSettingService.get(memberId));
    }

    @PatchMapping("/notification-settings")
    @Override
    public ApiResponse<NotificationSettingsResponse> updateNotificationSettings(
            @LoginMember Long memberId, @RequestBody NotificationSettingsUpdateRequest request) {
        return ApiResponse.success(notificationSettingService.update(memberId, request));
    }

    @GetMapping("/withdrawal-summary")
    @Override
    public ApiResponse<WithdrawalSummaryResponse> getWithdrawalSummary(@LoginMember Long memberId) {
        return ApiResponse.success(withdrawalService.getSummary(memberId));
    }

    @DeleteMapping
    @Override
    public ApiResponse<Void> withdraw(
            @LoginMember Long memberId, @Valid @RequestBody(required = false) WithdrawalRequest request) {
        // 사유 · 내용을 모두 생략하면 본문 없이 보내도 된다
        withdrawalService.withdraw(memberId, request == null ? WithdrawalRequest.empty() : request);
        return ApiResponse.success();
    }
}
