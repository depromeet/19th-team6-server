package com.example.demo.member.controller;

import com.example.demo.global.response.ApiResponse;
import com.example.demo.global.security.auth.LoginMember;
import com.example.demo.member.dto.GuestTokenRequest;
import com.example.demo.member.dto.GuestTokenResponse;
import com.example.demo.member.dto.MemberMeResponse;
import com.example.demo.member.service.MemberService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Member", description = "회원 API")
@RestController
@RequestMapping("/api/v1/members")
@RequiredArgsConstructor
public class MemberController {

    private final MemberService memberService;

    @Operation(
            summary = "게스트 회원 생성 및 토큰 발급",
            description = "deviceId 로 게스트 회원을 생성하고 Access Token 을 발급합니다. "
                    + "같은 deviceId 로 다시 호출하면 기존 회원에게 새 토큰만 발급합니다."
    )
    @SecurityRequirements // 인증 불필요
    @PostMapping("/guest")
    public ApiResponse<GuestTokenResponse> issueGuestToken(@Valid @RequestBody GuestTokenRequest request) {
        return ApiResponse.success(memberService.issueGuestToken(request.deviceId()));
    }

    @Operation(summary = "내 정보 조회", description = "토큰으로 식별한 현재 회원의 id 와 닉네임을 반환합니다.")
    @GetMapping("/me")
    public ApiResponse<MemberMeResponse> getMe(@LoginMember Long memberId) {
        return ApiResponse.success(memberService.getMe(memberId));
    }
}
