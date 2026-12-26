package com.example.demo.controller.member;

import com.example.demo.dto.member.CommunityProfileRequest;
import com.example.demo.dto.member.CommunityProfileResponse;
import com.example.demo.global.exception.ErrorResponse;
import com.example.demo.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Member", description = "내 정보 API")
public interface MemberApi {

    @Operation(summary = "커뮤니티 프로필 설정", description = "커뮤니티 닉네임: 1~10자, 한글 · 영어 · 숫자만, 공백 불가. 다른 회원이 쓰는 닉네임이면 409.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "설정 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 닉네임 형식 오류",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "M002 이미 사용 중인 닉네임",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<CommunityProfileResponse> updateCommunityProfile(Long memberId, CommunityProfileRequest request);
}
