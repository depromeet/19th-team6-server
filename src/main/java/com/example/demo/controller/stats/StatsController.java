package com.example.demo.controller.stats;

import com.example.demo.dto.stats.CategoryStatsResponse;
import com.example.demo.dto.stats.MonthlyStatsResponse;
import com.example.demo.dto.stats.ShouldIBuyStatsResponse;
import com.example.demo.global.response.ApiResponse;
import com.example.demo.global.security.LoginMember;
import com.example.demo.service.stats.StatsService;
import java.time.YearMonth;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/stats")
@RequiredArgsConstructor
public class StatsController implements StatsApi {

    private final StatsService statsService;

    @GetMapping("/monthly")
    @Override
    public ApiResponse<MonthlyStatsResponse> getMonthly(@LoginMember Long memberId,
                                                        @RequestParam YearMonth yearMonth) {
        return ApiResponse.success(statsService.getMonthly(memberId, yearMonth));
    }

    @GetMapping("/should-i-buy")
    @Override
    public ApiResponse<ShouldIBuyStatsResponse> getShouldIBuy(@LoginMember Long memberId,
                                                              @RequestParam YearMonth yearMonth) {
        return ApiResponse.success(statsService.getShouldIBuy(memberId, yearMonth));
    }

    @GetMapping("/categories/{categoryId}")
    @Override
    public ApiResponse<CategoryStatsResponse> getCategory(@LoginMember Long memberId,
                                                          @PathVariable Long categoryId,
                                                          @RequestParam YearMonth yearMonth) {
        return ApiResponse.success(statsService.getCategory(memberId, categoryId, yearMonth));
    }
}
