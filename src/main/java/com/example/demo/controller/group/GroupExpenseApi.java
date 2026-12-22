package com.example.demo.controller.group;

import com.example.demo.dto.group.ExpenseRankingResponse;
import com.example.demo.dto.group.GroupDailyExpenseResponse;
import com.example.demo.global.exception.ErrorResponse;
import com.example.demo.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;

@Tag(name = "Group", description = "그룹(절약방) API (만들기 / 초대코드 입장 / 채팅 목록 / 방 정보 · 설정 / 나가기)")
public interface GroupExpenseApi {

    @Operation(summary = "그룹 서랍 소비내역", description = """
            from ~ to 날짜별로 멤버 지출을 최신 날짜순으로 조회합니다 (최대 31일, 날짜는 한국 시간).
            멤버는 지출 많은 순이고, 그날 지출 · 수입 기록이 없는 멤버(recorded=false)는 맨 뒤입니다.
            일일소비 자동 업데이트를 끈 멤버와 그날 이후에 들어온 멤버는 빠집니다.
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400",
                    description = "C001 날짜 누락 · 형식 오류 / from > to / 미래 날짜 / 31일 초과",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "G002 멤버가 아님",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "G001 존재하지 않는 그룹",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<List<GroupDailyExpenseResponse>> getDailyExpenses(
            Long memberId, Long groupId,
            @Parameter(description = "시작 날짜", example = "2026-12-14") LocalDate from,
            @Parameter(description = "끝 날짜 (오늘까지)", example = "2026-12-20") LocalDate to);

    @Operation(summary = "어제의 소비왕", description = """
            한국 시간 어제 지출 순위를 최대 9명까지 조회합니다. 0원 · 기록 없는 멤버는 빠집니다.
            동점은 같은 순위이고 다음 순위는 건너뜁니다 (1, 1, 3). 동점끼리는 memberId 순입니다.
            일일소비 자동 업데이트를 끈 멤버와 오늘 들어온 멤버는 빠집니다.
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "G002 멤버가 아님",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "G001 존재하지 않는 그룹",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<ExpenseRankingResponse> getYesterdayRanking(Long memberId, Long groupId);
}
