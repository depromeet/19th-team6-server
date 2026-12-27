package com.example.demo.controller.transaction;

import com.example.demo.dto.transaction.BudgetAmountResponse;
import com.example.demo.dto.transaction.BudgetResponse;
import com.example.demo.dto.transaction.BudgetUpdateRequest;
import com.example.demo.dto.transaction.MonthlyLedgerResponse;
import com.example.demo.dto.transaction.MonthlyRecapResponse;
import com.example.demo.global.response.ApiResponse;
import com.example.demo.global.security.LoginMember;
import com.example.demo.service.transaction.LedgerService;
import jakarta.validation.Valid;
import java.time.YearMonth;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/ledger")
@RequiredArgsConstructor
public class LedgerController implements LedgerApi {

    private final LedgerService ledgerService;

    @GetMapping("/monthly")
    @Override
    public ApiResponse<MonthlyLedgerResponse> getMonthly(@LoginMember Long memberId,
                                                         @RequestParam YearMonth yearMonth) {
        return ApiResponse.success(ledgerService.getMonthly(memberId, yearMonth));
    }

    @GetMapping("/budget")
    @Override
    public ApiResponse<BudgetAmountResponse> getBudget(@LoginMember Long memberId,
                                                       @RequestParam YearMonth yearMonth) {
        return ApiResponse.success(ledgerService.getBudget(memberId, yearMonth));
    }

    @PutMapping("/budget")
    @Override
    public ApiResponse<BudgetResponse> updateBudget(@LoginMember Long memberId,
                                                    @Valid @RequestBody BudgetUpdateRequest request) {
        return ApiResponse.success(ledgerService.updateBudget(memberId, request.yearMonth(), request.budgetAmount()));
    }

    @GetMapping("/monthly-recap")
    @Override
    public ApiResponse<MonthlyRecapResponse> getMonthlyRecap(@LoginMember Long memberId,
                                                             @RequestParam YearMonth yearMonth) {
        return ApiResponse.success(ledgerService.getMonthlyRecap(memberId, yearMonth));
    }
}
