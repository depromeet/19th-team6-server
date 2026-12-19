package com.example.demo.controller.group;

import com.example.demo.dto.group.GroupCreateRequest;
import com.example.demo.dto.group.GroupDetailResponse;
import com.example.demo.dto.group.GroupFilter;
import com.example.demo.dto.group.GroupJoinRequest;
import com.example.demo.dto.group.GroupSettingsRequest;
import com.example.demo.dto.group.GroupSettingsResponse;
import com.example.demo.dto.group.GroupSummaryResponse;
import com.example.demo.dto.group.GroupUpdateRequest;
import com.example.demo.global.response.ApiResponse;
import com.example.demo.global.security.LoginMember;
import com.example.demo.service.group.GroupService;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/groups")
@RequiredArgsConstructor
public class GroupController implements GroupApi {

    private final GroupService groupService;

    @PostMapping
    @Override
    public ApiResponse<GroupDetailResponse> createGroup(@LoginMember Long memberId,
                                                        @Valid @RequestBody GroupCreateRequest request) {
        return ApiResponse.success(groupService.create(memberId, request));
    }

    @PostMapping("/join")
    @Override
    public ApiResponse<GroupDetailResponse> joinGroup(@LoginMember Long memberId,
                                                      @Valid @RequestBody GroupJoinRequest request) {
        return ApiResponse.success(groupService.join(memberId, request.inviteCode()));
    }

    @GetMapping
    @Override
    public ApiResponse<List<GroupSummaryResponse>> getGroups(@LoginMember Long memberId,
                                                             @RequestParam(defaultValue = "ALL") GroupFilter filter) {
        return ApiResponse.success(groupService.getGroups(memberId, filter));
    }

    @GetMapping("/{groupId}")
    @Override
    public ApiResponse<GroupDetailResponse> getGroup(@LoginMember Long memberId, @PathVariable Long groupId) {
        return ApiResponse.success(groupService.getDetail(groupId, memberId));
    }

    @PatchMapping("/{groupId}")
    @Override
    public ApiResponse<GroupDetailResponse> updateGroup(@LoginMember Long memberId, @PathVariable Long groupId,
                                                        @Valid @RequestBody GroupUpdateRequest request) {
        return ApiResponse.success(groupService.update(groupId, memberId, request));
    }

    @PatchMapping("/{groupId}/settings")
    @Override
    public ApiResponse<GroupSettingsResponse> updateSettings(@LoginMember Long memberId, @PathVariable Long groupId,
                                                             @RequestBody GroupSettingsRequest request) {
        return ApiResponse.success(groupService.updateSettings(groupId, memberId, request));
    }

    @DeleteMapping("/{groupId}/members/me")
    @Override
    public ApiResponse<Void> leaveGroup(@LoginMember Long memberId, @PathVariable Long groupId) {
        groupService.leave(groupId, memberId);
        return ApiResponse.success();
    }
}
