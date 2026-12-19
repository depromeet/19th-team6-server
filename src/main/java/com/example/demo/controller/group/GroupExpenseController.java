package com.example.demo.controller.group;

import com.example.demo.dto.group.ExpenseRankingResponse;
import com.example.demo.dto.group.GroupDailyExpenseResponse;
import com.example.demo.global.response.ApiResponse;
import com.example.demo.global.security.LoginMember;
import com.example.demo.service.group.GroupExpenseService;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/groups/{groupId}")
@RequiredArgsConstructor
public class GroupExpenseController implements GroupExpenseApi {

    private final GroupExpenseService groupExpenseService;

    @GetMapping("/daily-expenses")
    @Override
    public ApiResponse<List<GroupDailyExpenseResponse>> getDailyExpenses(
            @LoginMember Long memberId, @PathVariable Long groupId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ApiResponse.success(groupExpenseService.getDailyExpenses(groupId, memberId, from, to));
    }

    @GetMapping("/expense-ranking/yesterday")
    @Override
    public ApiResponse<ExpenseRankingResponse> getYesterdayRanking(@LoginMember Long memberId,
                                                                   @PathVariable Long groupId) {
        return ApiResponse.success(groupExpenseService.getYesterdayRanking(groupId, memberId));
    }
}
