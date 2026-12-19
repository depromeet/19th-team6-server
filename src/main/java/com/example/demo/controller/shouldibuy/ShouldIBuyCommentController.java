package com.example.demo.controller.shouldibuy;

import com.example.demo.dto.shouldibuy.CommentCreateRequest;
import com.example.demo.dto.shouldibuy.CommentListResponse;
import com.example.demo.dto.shouldibuy.CommentResponse;
import com.example.demo.global.response.ApiResponse;
import com.example.demo.global.security.LoginMember;
import com.example.demo.service.shouldibuy.ShouldIBuyCommentService;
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
@RequestMapping("/api/v1/should-i-buys/{shouldIBuyId}/comments")
@RequiredArgsConstructor
public class ShouldIBuyCommentController implements ShouldIBuyCommentApi {

    private final ShouldIBuyCommentService commentService;

    @GetMapping
    @Override
    public ApiResponse<CommentListResponse> getComments(@LoginMember Long memberId, @PathVariable Long shouldIBuyId) {
        return ApiResponse.success(commentService.getComments(shouldIBuyId, memberId));
    }

    @PostMapping
    @Override
    public ApiResponse<CommentResponse> createComment(@LoginMember Long memberId, @PathVariable Long shouldIBuyId,
                                                      @Valid @RequestBody CommentCreateRequest request) {
        return ApiResponse.success(commentService.create(shouldIBuyId, memberId, request));
    }

    @DeleteMapping("/{commentId}")
    @Override
    public ApiResponse<Void> deleteComment(@LoginMember Long memberId, @PathVariable Long shouldIBuyId,
                                           @PathVariable Long commentId) {
        commentService.delete(shouldIBuyId, commentId, memberId);
        return ApiResponse.success();
    }
}
