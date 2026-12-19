package com.example.demo.controller.group;

import com.example.demo.dto.group.GroupCreateRequest;
import com.example.demo.dto.group.GroupDetailResponse;
import com.example.demo.dto.group.GroupFilter;
import com.example.demo.dto.group.GroupJoinRequest;
import com.example.demo.dto.group.GroupSettingsRequest;
import com.example.demo.dto.group.GroupSettingsResponse;
import com.example.demo.dto.group.GroupSummaryResponse;
import com.example.demo.dto.group.GroupUpdateRequest;
import com.example.demo.global.exception.ErrorResponse;
import com.example.demo.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;

@Tag(name = "Group", description = "그룹(절약방) API (만들기 / 초대코드 입장 / 채팅 목록 / 방 정보 · 설정 / 나가기)")
public interface GroupApi {

    @Operation(summary = "방 만들기", description = "방을 만들고 자동으로 가입합니다. 채팅방에 '방을 만들었어요' 시스템 메시지가 남습니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "생성 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 방 이름 1~20자",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<GroupDetailResponse> createGroup(Long memberId, GroupCreateRequest request);

    @Operation(summary = "초대코드로 입장", description = """
            초대코드(SAVE4821)로 방에 들어갑니다. 소문자 · 하이픈 · 공백은 허용합니다.
            채팅방에 '들어왔어요' 시스템 메시지가 남고, 들어오기 전 대화는 안 읽은 수에 넣지 않습니다.
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "입장 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 초대코드 미입력",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "G003 없는 초대코드",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "G004 이미 참여 중 (동시 요청 포함)",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<GroupDetailResponse> joinGroup(Long memberId, GroupJoinRequest request);

    @Operation(summary = "채팅 목록", description = "내가 속한 방을 마지막 메시지 최신순으로 조회합니다. VOTING 은 투표 중인 살까말까가 있는 방, UNREAD 는 안 읽은 메시지가 있는 방입니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 잘못된 filter",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<List<GroupSummaryResponse>> getGroups(
            Long memberId, @Parameter(description = "필터 (기본 ALL)", example = "ALL") GroupFilter filter);

    @Operation(summary = "방 정보", description = "초대코드, 멤버(나를 맨 앞에), 이 방의 내 설정을 조회합니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "G002 멤버가 아님",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "G001 존재하지 않는 그룹",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<GroupDetailResponse> getGroup(Long memberId, Long groupId);

    @Operation(summary = "방 이름 · 썸네일 변경", description = "멤버 누구나 바꿀 수 있습니다. 두 값을 함께 보내고, thumbnailUrl 을 null 로 보내면 기본 썸네일로 되돌립니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "변경 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 방 이름 1~20자",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "G002 멤버가 아님",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "G001 존재하지 않는 그룹",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<GroupDetailResponse> updateGroup(Long memberId, Long groupId, GroupUpdateRequest request);

    @Operation(summary = "내 방 설정 변경", description = "알림 받기 · 일일소비 자동 업데이트 중 보낸 값만 바꿉니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "변경 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "G002 멤버가 아님",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "G001 존재하지 않는 그룹",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<GroupSettingsResponse> updateSettings(Long memberId, Long groupId, GroupSettingsRequest request);

    @Operation(summary = "방 나가기", description = "채팅방에 '나갔어요' 시스템 메시지가 남습니다. 내가 보낸 메시지와 올린 글은 그대로 남습니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "나가기 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "G002 멤버가 아님",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "G001 존재하지 않는 그룹",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<Void> leaveGroup(Long memberId, Long groupId);
}
