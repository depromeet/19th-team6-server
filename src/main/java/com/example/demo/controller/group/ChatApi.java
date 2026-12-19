package com.example.demo.controller.group;

import com.example.demo.dto.group.ChatMessageListResponse;
import com.example.demo.dto.group.ChatMessageResponse;
import com.example.demo.dto.group.ChatMessageSendRequest;
import com.example.demo.dto.group.ChatTransactionShareRequest;
import com.example.demo.dto.group.MonthlyRecapShareRequest;
import com.example.demo.dto.group.ReadRequest;
import com.example.demo.dto.group.ReadResponse;
import com.example.demo.global.exception.ErrorResponse;
import com.example.demo.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Chat", description = """
        그룹 채팅 API (전송 / 조회 / 읽음 / 소비 공유 / 월말결산 공유). 그룹 멤버만 이용할 수 있습니다.

        **실시간 수신 (WebSocket `/ws`)**: STOMP 없는 기본 WebSocket 이고 서버 → 앱 방향만 씁니다.
        - 연결: `Authorization: Bearer {accessToken}` 헤더 필수 (쿼리 파라미터 토큰은 받지 않음). 실패하면 핸드셰이크 401.
        - 토큰이 만료되면 서버가 close 코드 4401 로 끊습니다. 토큰을 갱신하고 다시 연결해 주세요.
        - 여러 기기 동시 연결 가능. 서버가 30초마다 ping 을 보내고, pong 이 없거나 너무 느린 연결은 끊습니다.
        - 메시지 형식: `{"type": "MESSAGE" | "SHOULD_I_BUY_UPDATED", "groupId": 1, "data": {...}}`
          - MESSAGE: data 는 메시지 조회 API 의 항목과 같고 isMine 은 받는 사람 기준입니다.
          - SHOULD_I_BUY_UPDATED: data 는 `{"shouldIBuyId": 3}` 입니다 (투표 / 취소 / 결정 / 수정 / 삭제). 필요하면 상세를 다시 조회해 주세요.
        - 실시간 전송은 보장되지 않습니다 (서버 큐가 가득 차 버려지거나, 연결이 끊긴 사이의 메시지).
          다시 연결하거나 화면에 들어올 때 마지막으로 받은 id 로 `GET /messages?afterId=` 를 호출해 빠진 메시지를 채워 주세요.
        """)
public interface ChatApi {

    @Operation(summary = "메시지 보내기", description = "TEXT 는 content(1~1000자)만, IMAGE 는 imageUrl(http(s), 500자)만 보냅니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "전송 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 입력값 오류",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "G002 그룹 멤버가 아님",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<ChatMessageResponse> sendMessage(Long memberId, Long groupId, ChatMessageSendRequest request);

    @Operation(summary = "소비 공유 카드 보내기", description = "내 지출 내역(최대 20건)을 카드 1개로 보냅니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "전송 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 입력값 오류 / G009 수입 내역",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "G002 그룹 멤버가 아님 / T002 남의 내역",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "T001 없는 내역",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<ChatMessageResponse> shareTransactions(Long memberId, Long groupId, ChatTransactionShareRequest request);

    @Operation(summary = "월말결산 공유", description = "아낀 금액은 서버가 그 달 목표 - 지출로 계산해 저장합니다(초과 지출이면 음수).")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "전송 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "G005 그 달 목표 없음",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "G002 그룹 멤버가 아님",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<ChatMessageResponse> shareMonthlyRecap(Long memberId, Long groupId, MonthlyRecapShareRequest request);

    @Operation(summary = "메시지 조회 (커서)", description = """
            결과는 항상 오래된 순입니다. beforeId: 그보다 오래된 size 개, afterId: 그 이후 size 개, 둘 다 없으면 최신 size 개.
            beforeId 와 afterId 를 함께 주면 400, size 는 1~100 (기본 50). 가입(재가입)한 뒤의 메시지만 보입니다.
            hasMore 는 조회한 방향에 메시지가 더 있는지입니다.
            실시간(/ws)으로 받지 못한 메시지(서버 큐가 가득 차 버려졌거나 연결이 끊긴 사이)는 마지막으로 받은 id 를 afterId 로 조회해 채웁니다.
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "G006 커서 둘 다 / G007 size 범위",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "G002 그룹 멤버가 아님",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<ChatMessageListResponse> getMessages(
            Long memberId, Long groupId,
            @Parameter(description = "이 id 보다 오래된 메시지") Long beforeId,
            @Parameter(description = "이 id 이후 메시지") Long afterId,
            @Parameter(description = "개수 (1~100, 기본 50)", example = "50") int size);

    @Operation(summary = "읽음 처리", description = "읽음 위치는 앞으로만 이동합니다 (더 오래된 id 를 보내면 그대로). 다른 방의 메시지면 400.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "처리 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "G008 이 방의 메시지가 아님",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "G002 그룹 멤버가 아님",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<ReadResponse> read(Long memberId, Long groupId, ReadRequest request);
}
