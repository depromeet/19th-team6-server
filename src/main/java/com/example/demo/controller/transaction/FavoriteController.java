package com.example.demo.controller.transaction;

import com.example.demo.dto.transaction.FavoriteCreateRequest;
import com.example.demo.dto.transaction.FavoriteListResponse;
import com.example.demo.dto.transaction.FavoriteResponse;
import com.example.demo.global.response.ApiResponse;
import com.example.demo.global.security.LoginMember;
import com.example.demo.service.transaction.FavoriteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/favorites")
@RequiredArgsConstructor
public class FavoriteController implements FavoriteApi {

    private final FavoriteService favoriteService;

    @GetMapping
    @Override
    public ApiResponse<FavoriteListResponse> getFavorites(@LoginMember Long memberId) {
        return ApiResponse.success(favoriteService.getFavorites(memberId));
    }

    @PostMapping
    @Override
    public ApiResponse<FavoriteResponse> addFavorite(@LoginMember Long memberId,
                                                     @Valid @RequestBody FavoriteCreateRequest request) {
        return ApiResponse.success(favoriteService.add(memberId, request));
    }

    @PatchMapping("/{favoriteId}")
    @Override
    public ApiResponse<FavoriteResponse> updateFavorite(@LoginMember Long memberId, @PathVariable Long favoriteId,
                                                        @Valid @RequestBody FavoriteCreateRequest request) {
        return ApiResponse.success(favoriteService.update(memberId, favoriteId, request));
    }

    @DeleteMapping("/{favoriteId}")
    @Override
    public ApiResponse<Void> deleteFavorite(@LoginMember Long memberId, @PathVariable Long favoriteId) {
        favoriteService.delete(memberId, favoriteId);
        return ApiResponse.success();
    }
}
