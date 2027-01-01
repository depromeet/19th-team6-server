package com.example.demo.controller.member;

import com.example.demo.dto.member.BlockRequest;
import com.example.demo.dto.member.BlockedMemberResponse;
import com.example.demo.global.response.ApiResponse;
import com.example.demo.global.security.LoginMember;
import com.example.demo.service.member.BlockService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/blocks")
@RequiredArgsConstructor
public class BlockController implements BlockApi {

    private final BlockService blockService;

    @PostMapping
    @Override
    public ApiResponse<Void> block(@LoginMember Long memberId, @Valid @RequestBody BlockRequest request) {
        blockService.block(memberId, request.memberId());
        return ApiResponse.success();
    }

    @DeleteMapping("/{blockedMemberId}")
    @Override
    public ApiResponse<Void> unblock(@LoginMember Long memberId, @PathVariable Long blockedMemberId) {
        blockService.unblock(memberId, blockedMemberId);
        return ApiResponse.success();
    }

    @GetMapping
    @Override
    public ApiResponse<List<BlockedMemberResponse>> getBlocks(@LoginMember Long memberId) {
        return ApiResponse.success(blockService.getBlocks(memberId));
    }
}
