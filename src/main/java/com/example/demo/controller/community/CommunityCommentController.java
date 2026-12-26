package com.example.demo.controller.community;

import com.example.demo.dto.community.CommunityCommentCreateRequest;
import com.example.demo.dto.community.CommunityCommentListResponse;
import com.example.demo.dto.community.CommunityCommentResponse;
import com.example.demo.global.response.ApiResponse;
import com.example.demo.global.security.LoginMember;
import com.example.demo.service.community.CommunityCommentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/community/posts/{postId}/comments")
@RequiredArgsConstructor
public class CommunityCommentController implements CommunityCommentApi {

    private final CommunityCommentService commentService;

    @GetMapping
    @Override
    public ApiResponse<CommunityCommentListResponse> getComments(@LoginMember Long memberId,
                                                                 @PathVariable Long postId) {
        return ApiResponse.success(commentService.getComments(postId, memberId));
    }

    @PostMapping
    @Override
    public ApiResponse<CommunityCommentResponse> createComment(@LoginMember Long memberId, @PathVariable Long postId,
                                                               @Valid @RequestBody CommunityCommentCreateRequest request) {
        return ApiResponse.success(commentService.create(postId, memberId, request));
    }

    @DeleteMapping("/{commentId}")
    @Override
    public ApiResponse<Void> deleteComment(@LoginMember Long memberId, @PathVariable Long postId,
                                           @PathVariable Long commentId) {
        commentService.delete(postId, commentId, memberId);
        return ApiResponse.success();
    }
}
