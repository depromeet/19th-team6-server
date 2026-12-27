package com.example.demo.controller.notice;

import com.example.demo.dto.notice.NoticeDetailResponse;
import com.example.demo.dto.notice.NoticeListResponse;
import com.example.demo.global.response.ApiResponse;
import com.example.demo.service.notice.NoticeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/notices")
@RequiredArgsConstructor
public class NoticeController implements NoticeApi {

    private final NoticeService noticeService;

    @GetMapping
    @Override
    public ApiResponse<NoticeListResponse> getNotices(@RequestParam(defaultValue = "0") int page,
                                                      @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(noticeService.getNotices(page, size));
    }

    @GetMapping("/{noticeId}")
    @Override
    public ApiResponse<NoticeDetailResponse> getNotice(@PathVariable Long noticeId) {
        return ApiResponse.success(noticeService.getNotice(noticeId));
    }
}
