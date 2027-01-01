package com.example.demo.controller.shouldibuy;

import com.example.demo.dto.shouldibuy.DecisionRequest;
import com.example.demo.dto.shouldibuy.GroupShouldIBuyFilter;
import com.example.demo.dto.shouldibuy.ShouldIBuyCreateRequest;
import com.example.demo.dto.shouldibuy.ShouldIBuyDetailResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyHistoryResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyListResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyResultBannerResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuySummaryResponse;
import com.example.demo.dto.shouldibuy.ShouldIBuyUpdateRequest;
import com.example.demo.dto.shouldibuy.VoteRequest;
import com.example.demo.global.exception.ErrorResponse;
import com.example.demo.global.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;

@Tag(name = "ShouldIBuy", description = "살까말까 API (작성 / 조회 / 투표 / 결정). 작성자와 글이 올라온 그룹의 현재 멤버가 접근할 수 있고, 커뮤니티 공개 글은 로그인한 누구나 볼 수 있습니다.")
public interface ShouldIBuyApi {

    @Operation(summary = "살까말까 작성", description = """
            BUY_OR_NOT(살까 말까)은 상품 1개, CHOICE(뭐 살까)는 상품 2개를 보냅니다.
            groupIds 는 모두 내가 속한 그룹이어야 하고, 그룹마다 채팅방에 살까말까 카드가 올라갑니다.
            community=true 면 커뮤니티 피드에도 공개되고 groupIds 를 비워도 됩니다 (둘 다 없으면 400).
            커뮤니티에 공개하려면 커뮤니티 닉네임이 필요합니다 (없으면 409 P003).
            마감 시간 = 지금(한국 시간) + duration. 링크 · 사진은 http(s) URL 만, 500자까지입니다.
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "작성 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 입력값 오류 / S011 상품 개수",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "S010 내 그룹이 아님",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "P003 커뮤니티 닉네임 없음",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<ShouldIBuyDetailResponse> createShouldIBuy(Long memberId, ShouldIBuyCreateRequest request);

    @Operation(summary = "살까말까 목록 (투표 중)", description = """
            그룹 탭(내 그룹들에 올라온 남의 글 중 투표 중, 여러 그룹에 올라와도 한 번만)과
            내 글 탭(내 글 중 투표 중)을 한 번에 줍니다. 두 탭의 개수(groupCount, mineCount)도 함께 줍니다.
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공")
    })
    ApiResponse<ShouldIBuyListResponse> getShouldIBuys(Long memberId);

    @Operation(summary = "결정 대기 목록", description = "마감 시간이 지났는데 아직 결정하지 않은 내 글입니다 (마감이 오래된 순).")
    ApiResponse<List<ShouldIBuySummaryResponse>> getPendingDecisions(Long memberId);

    @Operation(summary = "홈 결과 배너", description = """
            투표는 마감됐는데 결정(샀어요 / 안 샀어요)을 아직 안 남긴 내 글입니다. 최근 마감순, 최대 4개.
            배너 문구 "{title} 어떤 걸로 결정했나요?" 용이며, "새 고민 올리기" 배너는 앱이 붙입니다.
            결정하거나 삭제한 글은 바로 빠집니다. 그룹 탭 · 내 고민 탭 모두 같은 목록입니다.
            """)
    ApiResponse<List<ShouldIBuyResultBannerResponse>> getResultBanners(Long memberId);

    @Operation(summary = "살까말까 상세", description = """
            공유 그룹은 글이 올라온 그룹 중 작성자와 내가 함께 속한 그룹만 보여 줍니다.
            커뮤니티 공개 글을 작성자 · 그룹 멤버가 아닌 사람이 보면 작성자는 커뮤니티 닉네임으로, 공유 그룹은 빈 목록입니다.
            신고가 5건 이상 쌓인 커뮤니티 공개 글은 작성자 · 그룹 멤버가 아니면 404 입니다.
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "S002 접근 권한 없음",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "S001 존재하지 않는 살까말까",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<ShouldIBuyDetailResponse> getShouldIBuy(Long memberId, Long shouldIBuyId);

    @Operation(summary = "살까말까 수정", description = """
            수정 후의 전체 값을 보냅니다 (content · linkUrl · name 이 null 이면 비움). 상품은 productId 로 구분합니다.
            투표가 있으면 제목 · 내용 · 링크만 바뀌고, 상품명 · 가격 · 사진 · 공개 그룹 · 커뮤니티 공개가 기존 값과 다르면 409 입니다.
            그룹을 모두 빼면 community=true 여야 합니다 (아니면 400).
            유형 · 마감 시간은 바꿀 수 없고, 결정한 글은 수정할 수 없습니다.
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "수정 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 입력값 오류 / S008 상품 불일치",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "S002 접근 권한 없음 / S003 작성자 아님 / S010 내 그룹 아님",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "S006 이미 결정함 / S007 투표 후 잠긴 항목 변경",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<ShouldIBuyDetailResponse> updateShouldIBuy(Long memberId, Long shouldIBuyId,
                                                          ShouldIBuyUpdateRequest request);

    @Operation(summary = "살까말까 삭제", description = "작성자만 삭제할 수 있고, 올라간 모든 방에서 보이지 않게 됩니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "삭제 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "S002 접근 권한 없음 / S003 작성자 아님",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "S001 존재하지 않는 살까말까",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<Void> deleteShouldIBuy(Long memberId, Long shouldIBuyId);

    @Operation(summary = "투표 / 재투표", description = "살까 말까는 BUY / NOT_BUY, 뭐 살까는 PRODUCT + productId. 같은 값으로 다시 보내면 그대로입니다. 커뮤니티 사용자는 커뮤니티 닉네임이 필요합니다 (없으면 409 P003).")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "투표 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "S008 상품 불일치 / S009 유형에 맞지 않는 투표",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "S002 접근 권한 없음 / S004 작성자",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "S005 마감됨",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<ShouldIBuyDetailResponse> vote(Long memberId, Long shouldIBuyId, VoteRequest request);

    @Operation(summary = "투표 취소", description = "투표하지 않았으면 그대로입니다.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "취소 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "S002 접근 권한 없음 / S004 작성자",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "S005 마감됨",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<ShouldIBuyDetailResponse> cancelVote(Long memberId, Long shouldIBuyId);

    @Operation(summary = "결정 (샀어요 / 안 샀어요)", description = """
            작성자만 할 수 있고, 투표 중이어도 바로 마감합니다.
            BOUGHT: 뭐 살까는 productId 필수, 살까 말까는 생략하면 그 상품. NOT_BOUGHT: productId 를 보내지 않습니다.
            """)
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "결정 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 입력값 오류 / S008 상품 불일치",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "S002 접근 권한 없음 / S003 작성자 아님",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "409", description = "S006 이미 결정함",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<ShouldIBuyDetailResponse> decide(Long memberId, Long shouldIBuyId, DecisionRequest request);

    @Operation(summary = "그룹의 살까말까", description = "그룹에 올라온 글 (최신순, 멤버만). CLOSED = 시간이 지났거나(DECIDING) 결정된(DECIDED) 글.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "G002 그룹 멤버가 아님",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "G001 존재하지 않는 그룹",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<List<ShouldIBuySummaryResponse>> getGroupShouldIBuys(
            Long memberId, Long groupId, @Parameter(description = "필터 (기본 ALL)", example = "ALL") GroupShouldIBuyFilter filter);

    @Operation(summary = "내 살까말까 기록", description = "내가 쓴 살까말까 (그룹 · 커뮤니티 공개 모두, 최신순). 첫 페이지는 cursor 없이, 다음 페이지는 nextCursor 를 보냅니다. size 1~50, 기본 20.")
    @ApiResponses({
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
            @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "400", description = "C001 잘못된 size / P004 잘못된 커서",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    ApiResponse<ShouldIBuyHistoryResponse> getMyHistory(
            Long memberId,
            @Parameter(description = "다음 페이지 커서 (첫 페이지는 생략)") String cursor,
            @Parameter(description = "페이지 크기 (1~50, 기본 20)", example = "20") int size);
}
