package com.example.demo.controller.group;

import com.example.demo.dto.group.TransactionShareRequest;
import com.example.demo.dto.group.TransactionShareResponse;
import com.example.demo.global.response.ApiResponse;
import com.example.demo.global.security.LoginMember;
import com.example.demo.service.group.ChatMessageService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** 가계부 내역 화면에서 여러 그룹으로 공유. 채팅 기능이라 TransactionController 와 분리했다. */
@RestController
@RequiredArgsConstructor
public class TransactionShareController implements TransactionShareApi {

    private final ChatMessageService chatMessageService;

    @PostMapping("/api/v1/transactions/share")
    @Override
    public ApiResponse<List<TransactionShareResponse>> shareTransactions(
            @LoginMember Long memberId, @Valid @RequestBody TransactionShareRequest request) {
        return ApiResponse.success(chatMessageService.shareTransactionsToGroups(memberId, request));
    }
}
