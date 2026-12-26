package com.example.demo.controller.community;

import com.example.demo.dto.community.CommunityFeedResponse;
import com.example.demo.dto.community.CommunityFeedTab;
import com.example.demo.dto.community.CommunityPostListResponse;
import com.example.demo.global.response.ApiResponse;
import com.example.demo.global.security.LoginMember;
import com.example.demo.service.community.CommunityFeedService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class CommunityFeedController implements CommunityFeedApi {

    private final CommunityFeedService feedService;

    @GetMapping("/community/feed")
    @Override
    public ApiResponse<CommunityFeedResponse> getFeed(@LoginMember Long memberId,
                                                      @RequestParam(defaultValue = "ALL") CommunityFeedTab tab,
                                                      @RequestParam(required = false) String cursor,
                                                      @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(feedService.getFeed(memberId, tab, cursor, size));
    }

    @GetMapping("/community/search")
    @Override
    public ApiResponse<CommunityPostListResponse> search(@LoginMember Long memberId, @RequestParam String q,
                                                         @RequestParam(required = false) String cursor,
                                                         @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(feedService.search(memberId, q, cursor, size));
    }

    @GetMapping("/members/me/community/posts")
    @Override
    public ApiResponse<CommunityPostListResponse> getMyPosts(@LoginMember Long memberId,
                                                             @RequestParam(required = false) String cursor,
                                                             @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(feedService.getMyPosts(memberId, cursor, size));
    }

    @GetMapping("/members/me/community/bookmarks")
    @Override
    public ApiResponse<CommunityPostListResponse> getMyBookmarks(@LoginMember Long memberId,
                                                                 @RequestParam(required = false) String cursor,
                                                                 @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(feedService.getMyBookmarks(memberId, cursor, size));
    }

    @GetMapping("/members/me/community/commented-posts")
    @Override
    public ApiResponse<CommunityPostListResponse> getMyCommentedPosts(@LoginMember Long memberId,
                                                                      @RequestParam(required = false) String cursor,
                                                                      @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.success(feedService.getMyCommentedPosts(memberId, cursor, size));
    }
}
