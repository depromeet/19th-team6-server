package com.example.demo.controller.auth;

import com.example.demo.dto.auth.AppleLoginRequest;
import com.example.demo.dto.auth.KakaoLoginRequest;
import com.example.demo.dto.auth.LoginResponse;
import com.example.demo.dto.auth.ReissueRequest;
import com.example.demo.dto.auth.TokenResponse;
import com.example.demo.global.exception.ErrorResponse;
import com.example.demo.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Auth", description = "인증 API (소셜 로그인, 토큰 재발급)")
public interface AuthApi {

    @Operation(
            summary = "카카오 로그인",
            description = """
                    iOS 카카오 SDK 로 받은 카카오 accessToken 으로 로그인합니다.
                    가입되지 않은 카카오 계정이면 자동으로 회원가입됩니다.
                    isNewMember: 온보딩(POST /api/v1/members/me/onboarding)을 아직 끝내지 않았으면 true (가입 직후 · 온보딩 도중 재로그인 포함).
                    true 면 약관 동의 · 이름 입력 화면 → 온보딩 호출 → 홈 순서로 진행합니다.
                    """
    )
    @SecurityRequirements
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "로그인 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 요청 값 누락",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "A005 유효하지 않은 카카오 토큰",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "502", description = "A006 카카오 서버 통신 오류",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<LoginResponse> kakaoLogin(KakaoLoginRequest request);

    @Operation(
            summary = "애플 로그인",
            description = """
                    iOS Sign in with Apple 로 받은 identityToken(JWT) 으로 로그인합니다.
                    서버가 Apple 공개키로 서명과 iss / aud / exp 를 검증합니다.
                    가입되지 않은 애플 계정이면 기본 닉네임으로 자동 회원가입됩니다.
                    isNewMember: 온보딩(POST /api/v1/members/me/onboarding)을 아직 끝내지 않았으면 true (가입 직후 · 온보딩 도중 재로그인 포함).
                    true 면 약관 동의 · 이름 입력 화면 → 온보딩 호출 → 홈 순서로 진행합니다.
                    """
    )
    @SecurityRequirements
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "로그인 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 요청 값 누락",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "A008 유효하지 않은 애플 토큰",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "502", description = "A009 애플 서버 통신 오류",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<LoginResponse> appleLogin(AppleLoginRequest request);

    @Operation(
            summary = "토큰 재발급",
            description = """
                    refreshToken 으로 accessToken / refreshToken 을 모두 새로 발급합니다.
                    기존 refreshToken 은 즉시 무효화되므로 응답의 refreshToken 으로 교체해 저장해야 합니다.
                    """
    )
    @SecurityRequirements
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "재발급 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 요청 값 누락",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "401", description = "A007 유효하지 않은 리프레시 토큰",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<TokenResponse> reissue(ReissueRequest request);
}
