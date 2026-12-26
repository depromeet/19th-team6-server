package com.example.demo.controller.report;

import com.example.demo.dto.report.ReportRequest;
import com.example.demo.global.response.ApiResponse;
import com.example.demo.global.security.LoginMember;
import com.example.demo.service.report.ReportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
public class ReportController implements ReportApi {

    private final ReportService reportService;

    @PostMapping
    @Override
    public ApiResponse<Void> report(@LoginMember Long memberId, @Valid @RequestBody ReportRequest request) {
        reportService.report(memberId, request);
        return ApiResponse.success();
    }
}
