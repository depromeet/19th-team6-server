package com.example.demo.controller.shouldibuy;

import com.example.demo.dto.shouldibuy.DecisionRequest;
import com.example.demo.dto.shouldibuy.GroupShouldIBuyFilter;
import com.example.demo.dto.shouldibuy.ShouldIBuyCreateRequest;
import com.example.demo.dto.shouldibuy.ShouldIBuyDetailResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyHistoryResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyListResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyResultBannerResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuySummaryResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyUpdateRequest;
import com.example.demo.dto.shouldibuy.VoteRequest;
import com.example.demo.global.response.ApiResponse;
import com.example.demo.global.security.LoginMember;
import com.example.demo.service.shouldibuy.ShouldIBuyService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ShouldIBuyController implements ShouldIBuyApi {

    private final ShouldIBuyService shouldIBuyService;

    @PostMapping("/should-i-buys")
    @Override
    public ApiResponse<ShouldIBuyDetailResponse> createShouldIBuy(@LoginMember Long memberId,
                                                                  @Valid @RequestBody ShouldIBuyCreateRequest request) {
        return ApiResponse.success(shouldIBuyService.create(memberId, request));
    }

    @GetMapping("/should-i-buys")
    @Override
    public ApiResponse<ShouldIBuyListResponse> getShouldIBuys(@LoginMember Long memberId) {
        return ApiResponse.success(shouldIBuyService.getList(memberId));
    }

    @GetMapping("/should-i-buys/pending-decisions")
    @Override
    public ApiResponse<List<ShouldIBuySummaryResponse>> getPendingDecisions(@LoginMember Long memberId) {
        return ApiResponse.success(shouldIBuyService.getPendingDecisions(memberId));
    }

    @GetMapping("/should-i-buys/result-banners")
    @Override
    public ApiResponse<List<ShouldIBuyResultBannerResponse>> getResultBanners(@LoginMember Long memberId) {
        return ApiResponse.success(shouldIBuyService.getResultBanners(memberId));
    }

    @GetMapping("/should-i-buys/{shouldIBuyId}")
    @Override
    public ApiResponse<ShouldIBuyDetailResponse> getShouldIBuy(@LoginMember Long memberId,
                                                               @PathVariable Long shouldIBuyId) {
        return ApiResponse.success(shouldIBuyService.getDetail(shouldIBuyId, memberId));
    }

    @PatchMapping("/should-i-buys/{shouldIBuyId}")
    @Override
    public ApiResponse<ShouldIBuyDetailResponse> updateShouldIBuy(@LoginMember Long memberId,
                                                                  @PathVariable Long shouldIBuyId,
                                                                  @Valid @RequestBody ShouldIBuyUpdateRequest request) {
        return ApiResponse.success(shouldIBuyService.update(shouldIBuyId, memberId, request));
    }

    @DeleteMapping("/should-i-buys/{shouldIBuyId}")
    @Override
    public ApiResponse<Void> deleteShouldIBuy(@LoginMember Long memberId, @PathVariable Long shouldIBuyId) {
        shouldIBuyService.delete(shouldIBuyId, memberId);
        return ApiResponse.success();
    }

    @PutMapping("/should-i-buys/{shouldIBuyId}/vote")
    @Override
    public ApiResponse<ShouldIBuyDetailResponse> vote(@LoginMember Long memberId, @PathVariable Long shouldIBuyId,
                                                      @Valid @RequestBody VoteRequest request) {
        return ApiResponse.success(shouldIBuyService.vote(shouldIBuyId, memberId, request));
    }

    @DeleteMapping("/should-i-buys/{shouldIBuyId}/vote")
    @Override
    public ApiResponse<ShouldIBuyDetailResponse> cancelVote(@LoginMember Long memberId,
                                                            @PathVariable Long shouldIBuyId) {
        return ApiResponse.success(shouldIBuyService.cancelVote(shouldIBuyId, memberId));
    }

    @PostMapping("/should-i-buys/{shouldIBuyId}/decision")
    @Override
    public ApiResponse<ShouldIBuyDetailResponse> decide(@LoginMember Long memberId, @PathVariable Long shouldIBuyId,
                                                        @Valid @RequestBody DecisionRequest request) {
        return ApiResponse.success(shouldIBuyService.decide(shouldIBuyId, memberId, request));
    }

    @GetMapping("/groups/{groupId}/should-i-buys")
    @Override
    public ApiResponse<List<ShouldIBuySummaryResponse>> getGroupShouldIBuys(
            @LoginMember Long memberId, @PathVariable Long groupId,
            @RequestParam(defaultValue = "ALL") GroupShouldIBuyFilter filter) {
        return ApiResponse.success(shouldIBuyService.getGroupList(groupId, memberId, filter));
    }

    @GetMapping("/members/me/should-i-buys")
    @Override
    public ApiResponse<ShouldIBuyHistoryResponse> getMyHistory(@LoginMember Long memberId,
                                                               @RequestParam(required = false) String cursor,
                                                               @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(shouldIBuyService.getMyHistory(memberId, cursor, size));
    }
}
