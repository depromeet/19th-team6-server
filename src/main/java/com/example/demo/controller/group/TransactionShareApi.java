package com.example.demo.controller.group;

import com.example.demo.dto.group.TransactionShareRequest;
import com.example.demo.dto.group.TransactionShareResponse;
import com.example.demo.global.exception.ErrorResponse;
import com.example.demo.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;

@Tag(name = "Chat", description = "그룹 채팅 API")
public interface TransactionShareApi {

    @Operation(summary = "내역을 여러 그룹에 공유", description = """
            내역마다 보낼 그룹을 고릅니다 (items 최대 20개). 그룹마다 그 그룹에 보낼 내역을 소비 공유 카드 1개로 묶어 보냅니다.
            그룹은 모두 내 그룹, 내역은 모두 내 지출이어야 합니다.
            보낸 그룹은 내역의 공유 그룹으로 남아 내역 조회의 sharedGroups 에 보입니다 (내역 수정의 groupIds 로 바꿀 수 있음).
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "전송 성공 (그룹별 카드)"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 입력값 오류 / G009 수입 내역",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "G002 내 그룹이 아님 / T002 남의 내역",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "T001 없는 내역",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<List<TransactionShareResponse>> shareTransactions(Long memberId, TransactionShareRequest request);
}
