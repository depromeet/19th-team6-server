package com.example.demo.controller.auth;

import com.example.demo.dto.auth.AppleLoginRequest;
import com.example.demo.dto.auth.KakaoLoginRequest;
import com.example.demo.dto.auth.LoginResponse;
import com.example.demo.dto.auth.ReissueRequest;
import com.example.demo.dto.auth.TokenResponse;
import com.example.demo.global.response.ApiResponse;
import com.example.demo.service.auth.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController implements AuthApi {

    private final AuthService authService;

    @PostMapping("/kakao")
    @Override
    public ApiResponse<LoginResponse> kakaoLogin(@Valid @RequestBody KakaoLoginRequest request) {
        return ApiResponse.success(authService.kakaoLogin(request.accessToken()));
    }

    @PostMapping("/apple")
    @Override
    public ApiResponse<LoginResponse> appleLogin(@Valid @RequestBody AppleLoginRequest request) {
        return ApiResponse.success(authService.appleLogin(request.identityToken()));
    }

    @PostMapping("/reissue")
    @Override
    public ApiResponse<TokenResponse> reissue(@Valid @RequestBody ReissueRequest request) {
        return ApiResponse.success(authService.reissue(request.refreshToken()));
    }
}
