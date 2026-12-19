package com.example.demo.controller.group;

import com.example.demo.dto.group.ChatMessageListResponse;
import com.example.demo.dto.group.ChatMessageResponse;
import com.example.demo.dto.group.ChatMessageSendRequest;
import com.example.demo.dto.group.ChatTransactionShareRequest;
import com.example.demo.dto.group.MonthlyRecapShareRequest;
import com.example.demo.dto.group.ReadRequest;
import com.example.demo.dto.group.ReadResponse;
import com.example.demo.global.response.ApiResponse;
import com.example.demo.global.security.LoginMember;
import com.example.demo.service.group.ChatMessageService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/groups/{groupId}")
@RequiredArgsConstructor
public class ChatController implements ChatApi {

    private final ChatMessageService chatMessageService;

    @PostMapping("/messages")
    @Override
    public ApiResponse<ChatMessageResponse> sendMessage(@LoginMember Long memberId, @PathVariable Long groupId,
                                                        @Valid @RequestBody ChatMessageSendRequest request) {
        return ApiResponse.success(chatMessageService.send(groupId, memberId, request));
    }

    @PostMapping("/messages/transactions")
    @Override
    public ApiResponse<ChatMessageResponse> shareTransactions(@LoginMember Long memberId, @PathVariable Long groupId,
                                                              @Valid @RequestBody ChatTransactionShareRequest request) {
        return ApiResponse.success(chatMessageService.shareTransactions(groupId, memberId, request.transactionIds()));
    }

    @PostMapping("/messages/monthly-recap")
    @Override
    public ApiResponse<ChatMessageResponse> shareMonthlyRecap(@LoginMember Long memberId, @PathVariable Long groupId,
                                                              @Valid @RequestBody MonthlyRecapShareRequest request) {
        return ApiResponse.success(chatMessageService.shareMonthlyRecap(groupId, memberId, request.yearMonth()));
    }

    @GetMapping("/messages")
    @Override
    public ApiResponse<ChatMessageListResponse> getMessages(
            @LoginMember Long memberId, @PathVariable Long groupId,
            @RequestParam(required = false) Long beforeId,
            @RequestParam(required = false) Long afterId,
            @RequestParam(defaultValue = "" + ChatMessageService.DEFAULT_PAGE_SIZE) int size) {
        return ApiResponse.success(chatMessageService.getMessages(groupId, memberId, beforeId, afterId, size));
    }

    @PutMapping("/read")
    @Override
    public ApiResponse<ReadResponse> read(@LoginMember Long memberId, @PathVariable Long groupId,
                                          @Valid @RequestBody ReadRequest request) {
        return ApiResponse.success(chatMessageService.read(groupId, memberId, request.messageId()));
    }
}
