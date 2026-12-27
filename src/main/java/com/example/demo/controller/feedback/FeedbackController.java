package com.example.demo.controller.feedback;

import com.example.demo.dto.feedback.FeedbackRequest;
import com.example.demo.global.response.ApiResponse;
import com.example.demo.global.security.LoginMember;
import com.example.demo.service.feedback.FeedbackService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/feedbacks")
@RequiredArgsConstructor
public class FeedbackController implements FeedbackApi {

    private final FeedbackService feedbackService;

    @PostMapping
    @Override
    public ApiResponse<Void> send(@LoginMember Long memberId, @Valid @RequestBody FeedbackRequest request) {
        feedbackService.send(memberId, request);
        return ApiResponse.success();
    }
}
