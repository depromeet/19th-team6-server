package com.example.demo.controller.transaction;

import com.example.demo.dto.transaction.MonthlyTransactionsResponse;
import com.example.demo.dto.transaction.RecentTransactionResponse;
import com.example.demo.dto.transaction.TransactionBulkRequest;
import com.example.demo.dto.transaction.TransactionRequest;
import com.example.demo.dto.transaction.TransactionResponse;
import com.example.demo.dto.transaction.TransactionUpdateRequest;
import com.example.demo.global.response.ApiResponse;
import com.example.demo.global.security.LoginMember;
import com.example.demo.service.transaction.FavoriteService;
import com.example.demo.service.transaction.TransactionService;
import jakarta.validation.Valid;
import java.time.YearMonth;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/transactions")
@RequiredArgsConstructor
public class TransactionController implements TransactionApi {

    private final TransactionService transactionService;
    private final FavoriteService favoriteService;

    @PostMapping
    @Override
    public ApiResponse<TransactionResponse> createTransaction(@LoginMember Long memberId,
                                                              @Valid @RequestBody TransactionRequest request) {
        return ApiResponse.success(transactionService.create(memberId, request));
    }

    @PostMapping("/bulk")
    @Override
    public ApiResponse<List<TransactionResponse>> createTransactions(@LoginMember Long memberId,
                                                                     @Valid @RequestBody TransactionBulkRequest request) {
        return ApiResponse.success(transactionService.createAll(memberId, request.transactions()));
    }

    @PostMapping("/from-favorite/{favoriteId}")
    @Override
    public ApiResponse<TransactionResponse> createTransactionFromFavorite(@LoginMember Long memberId,
                                                                          @PathVariable Long favoriteId) {
        return ApiResponse.success(favoriteService.record(memberId, favoriteId));
    }

    @PatchMapping("/{transactionId}")
    @Override
    public ApiResponse<TransactionResponse> updateTransaction(@LoginMember Long memberId,
                                                              @PathVariable Long transactionId,
                                                              @Valid @RequestBody TransactionUpdateRequest request) {
        return ApiResponse.success(transactionService.update(memberId, transactionId, request));
    }

    @DeleteMapping("/{transactionId}")
    @Override
    public ApiResponse<Void> deleteTransaction(@LoginMember Long memberId, @PathVariable Long transactionId) {
        transactionService.delete(memberId, transactionId);
        return ApiResponse.success();
    }

    @GetMapping
    @Override
    public ApiResponse<MonthlyTransactionsResponse> getMonthlyTransactions(
            @LoginMember Long memberId,
            @RequestParam int year,
            @RequestParam int month) {
        return ApiResponse.success(transactionService.getMonthly(memberId, YearMonth.of(year, month)));
    }

    @GetMapping("/recent")
    @Override
    public ApiResponse<List<RecentTransactionResponse>> getRecentTransactions(
            @LoginMember Long memberId,
            @RequestParam Long categoryId,
            @RequestParam(defaultValue = "" + TransactionService.MAX_RECENT_LIMIT) int limit) {
        return ApiResponse.success(transactionService.getRecent(memberId, categoryId, limit));
    }
}
