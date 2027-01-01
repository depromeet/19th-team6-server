package com.example.demo.controller.member;

import com.example.demo.dto.member.CommunityProfileRequest;
import com.example.demo.dto.member.CommunityProfileResponse;
import com.example.demo.dto.member.MyInfoResponse;
import com.example.demo.dto.member.NotificationSettingsResponse;
import com.example.demo.dto.member.NotificationSettingsUpdateRequest;
import com.example.demo.dto.member.OnboardingRequest;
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

    @Operation(summary = "내 정보 조회", description = """
            마이 탭 상단. 커뮤니티 닉네임은 설정 전이면 null.
            onboardingCompleted: 온보딩(약관 동의 + 닉네임 설정)을 끝냈는지, marketingAgreed: 마케팅 수신 동의 여부 (온보딩 전이면 false).
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "M001 없는 회원",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<MyInfoResponse> getMyInfo(Long memberId);

    @Operation(summary = "온보딩 (약관 동의 + 닉네임 설정)", description = """
            로그인 응답의 isNewMember 가 true 면 약관 동의 · 이름 입력 화면을 보여 주고 이 API 를 호출한 뒤 홈으로 이동합니다.
            온보딩을 끝내기 전에는 앱을 껐다 켜서 다시 로그인해도 isNewMember 가 true 입니다.
            닉네임: 1~10자, 한글(자음 · 모음 포함) · 영어 · 숫자만, 공백 · 특수문자 불가 (프로필 수정과 같은 규칙).
            agreeAge14 · agreeTerms 는 true 여야 하고, agreePrivacy · agreeMarketing 은 선택입니다 (생략하면 false).
            응답은 내 정보 조회와 같습니다.
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "온보딩 완료"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 닉네임 형식 오류 · 필수 약관 미동의",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "M003 이미 온보딩을 완료한 회원",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<MyInfoResponse> completeOnboarding(Long memberId, OnboardingRequest request);

    @Operation(summary = "프로필 수정", description = """
            닉네임: 1~10자, 한글(자음 · 모음 포함) · 영어 · 숫자만, 공백 · 특수문자 불가 (중복 허용). 기존 닉네임은 규칙에 안 맞아도 수정할 때까지 그대로 둡니다.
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

    @Operation(summary = "커뮤니티 프로필 설정", description = "커뮤니티 닉네임: 1~10자, 한글(자음 · 모음 포함) · 영어 · 숫자만, 공백 · 특수문자 불가. 다른 회원이 쓰는 닉네임이면 409.")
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
            삭제: 가계부(내역 · 카테고리 · 즐겨찾기 · 요약 · 결산), 살까말까 글(내 글에 달린 댓글 · 투표 포함), 커뮤니티 글 · 댓글,
            다른 사람 살까말까에 단 댓글, 북마크, 알림 설정, refresh token. 다른 사람의 답글이 달린 내 댓글은 내용 · 사진을 비운
            자리표시로 남고 답글은 그대로 보입니다 (살까말까는 deleted=true, 작성자 "탈퇴한 뭉치").
            남음: 보낸 채팅(글 · 사진 · 월말결산), 다른 사람 글에 한 투표(투표 수 그대로, 투표자는 익명).
            속한 그룹은 모두 나가고, 남는 채팅 · 자리표시의 작성자는 닉네임 "탈퇴한 뭉치", 프로필 사진 null 로 보입니다.
            이후 기존 토큰은 401 이고, 같은 소셜 계정으로 로그인하면 새 회원으로 가입됩니다.
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "탈퇴 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 사유 값 · 내용 길이 오류",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<Void> withdraw(Long memberId, WithdrawalRequest request);
}
