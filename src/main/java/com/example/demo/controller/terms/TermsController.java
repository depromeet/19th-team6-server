package com.example.demo.controller.terms;

import com.example.demo.dto.terms.TermsResponse;
import com.example.demo.global.response.ApiResponse;
import com.example.demo.service.terms.TermsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/terms")
@RequiredArgsConstructor
public class TermsController implements TermsApi {

    private final TermsService termsService;

    /** 없는 type 도 404 로 돌려주려고 enum 대신 문자열로 받는다 (enum 변환 실패는 400). */
    @GetMapping("/{type}")
    @Override
    public ApiResponse<TermsResponse> getTerms(@PathVariable String type) {
        return ApiResponse.success(termsService.getTerms(type));
    }
}
