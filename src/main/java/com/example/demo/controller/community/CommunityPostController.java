package com.example.demo.controller.community;

import com.example.demo.dto.community.CommunityPostDetailResponse;
import com.example.demo.dto.community.CommunityPostRequest;
import com.example.demo.global.response.ApiResponse;
import com.example.demo.global.security.LoginMember;
import com.example.demo.service.community.CommunityPostService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/community/posts")
@RequiredArgsConstructor
public class CommunityPostController implements CommunityPostApi {

    private final CommunityPostService postService;

    @PostMapping
    @Override
    public ApiResponse<CommunityPostDetailResponse> createPost(@LoginMember Long memberId,
                                                               @Valid @RequestBody CommunityPostRequest request) {
        return ApiResponse.success(postService.create(memberId, request));
    }

    @GetMapping("/{postId}")
    @Override
    public ApiResponse<CommunityPostDetailResponse> getPost(@LoginMember Long memberId, @PathVariable Long postId) {
        return ApiResponse.success(postService.getDetail(postId, memberId));
    }

    @PatchMapping("/{postId}")
    @Override
    public ApiResponse<CommunityPostDetailResponse> updatePost(@LoginMember Long memberId, @PathVariable Long postId,
                                                               @Valid @RequestBody CommunityPostRequest request) {
        return ApiResponse.success(postService.update(postId, memberId, request));
    }

    @DeleteMapping("/{postId}")
    @Override
    public ApiResponse<Void> deletePost(@LoginMember Long memberId, @PathVariable Long postId) {
        postService.delete(postId, memberId);
        return ApiResponse.success();
    }

    @PutMapping("/{postId}/bookmark")
    @Override
    public ApiResponse<Void> bookmark(@LoginMember Long memberId, @PathVariable Long postId) {
        postService.bookmark(postId, memberId);
        return ApiResponse.success();
    }

    @DeleteMapping("/{postId}/bookmark")
    @Override
    public ApiResponse<Void> unbookmark(@LoginMember Long memberId, @PathVariable Long postId) {
        postService.unbookmark(postId, memberId);
        return ApiResponse.success();
    }
}
