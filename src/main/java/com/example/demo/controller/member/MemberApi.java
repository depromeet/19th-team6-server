package com.example.demo.controller.member;

import com.example.demo.dto.member.CommunityProfileRequest;
import com.example.demo.dto.member.CommunityProfileResponse;
import com.example.demo.dto.member.MyInfoResponse;
import com.example.demo.dto.member.NotificationSettingsResponse;
import com.example.demo.dto.member.NotificationSettingsUpdateRequest;
import com.example.demo.dto.member.ProfileUpdateRequest;
import com.example.demo.dto.member.WithdrawalRequest;
import com.example.demo.dto.member.WithdrawalSummaryResponse;
import com.example.demo.global.exception.ErrorResponse;
import com.example.demo.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Member", description = "내 정보 API")
public interface MemberApi {

    @Operation(summary = "내 정보 조회", description = "마이 탭 상단. 커뮤니티 닉네임은 설정 전이면 null.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "M001 없는 회원",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<MyInfoResponse> getMyInfo(Long memberId);

    @Operation(summary = "프로필 수정", description = """
            닉네임: 1~10자, 한글 · 영어 · 숫자만, 공백 불가 (중복 허용). 기존 닉네임은 규칙에 안 맞아도 수정할 때까지 그대로 둡니다.
            프로필 사진: 사진 업로드 API(purpose=PROFILE)로 받은 imageUrl. null 이면 기본 이미지로 돌아갑니다.
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "수정 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 닉네임 형식 · 사진 주소 오류",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<MyInfoResponse> updateProfile(Long memberId, ProfileUpdateRequest request);

    @Operation(summary = "로그아웃", description = "저장된 refresh token 을 지웁니다 (이후 reissue 는 401). 이미 로그아웃했어도 200.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "로그아웃 성공")
    })
    ApiResponse<Void> logout(Long memberId);

    @Operation(summary = "커뮤니티 프로필 설정", description = "커뮤니티 닉네임: 1~10자, 한글 · 영어 · 숫자만, 공백 불가. 다른 회원이 쓰는 닉네임이면 409.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "설정 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 닉네임 형식 오류",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "M002 이미 사용 중인 닉네임",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<CommunityProfileResponse> updateCommunityProfile(Long memberId, CommunityProfileRequest request);

    @Operation(summary = "알림 설정 조회", description = """
            한 번도 바꾸지 않았으면 기본값(기록 알림 · 내 글 댓글만 false, 나머지 true)을 돌려줍니다.
            그룹별 알림(채팅방 설정)과는 별개입니다.
            """)
    ApiResponse<NotificationSettingsResponse> getNotificationSettings(Long memberId);

    @Operation(summary = "알림 설정 수정", description = "보낸 항목만 바꾸고, 빠지거나 null 인 항목은 그대로 둡니다. 바뀐 전체 설정을 돌려줍니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "수정 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 값이 true/false 가 아님",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<NotificationSettingsResponse> updateNotificationSettings(Long memberId,
                                                                         NotificationSettingsUpdateRequest request);

    @Operation(summary = "탈퇴 안내 정보", description = "탈퇴 화면에 보여 줄 가계부 기록 수 · 내가 올린 살까말까 수 (삭제한 것 제외).")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공")
    })
    ApiResponse<WithdrawalSummaryResponse> getWithdrawalSummary(Long memberId);

    @Operation(summary = "회원 탈퇴", description = """
            사유(0개 이상)와 내용(0~500자)은 회원과 연결하지 않고 따로 저장합니다. 둘 다 생략하면 본문 없이 보내도 됩니다.
            삭제: 가계부(내역 · 카테고리 · 즐겨찾기 · 요약 · 결산), 살까말까 글 · 투표(내 글에 달린 댓글 · 투표 포함), 북마크, 알림 설정, refresh token.
            속한 그룹은 모두 나갑니다 (보낸 채팅은 남음). 커뮤니티 글 · 댓글, 다른 사람 살까말까에 단 댓글, 채팅은 남고
            작성자는 닉네임 "탈퇴한 뭉치", 프로필 사진 null 로 보입니다.
            이후 기존 토큰은 401 이고, 같은 소셜 계정으로 로그인하면 새 회원으로 가입됩니다.
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "탈퇴 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 사유 값 · 내용 길이 오류",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<Void> withdraw(Long memberId, WithdrawalRequest request);
}
