package com.example.demo.dto.group;

import com.example.demo.entity.group.MessageType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

/**
 * 채팅 메시지. type 에 맞는 필드만 채운다:
 * TEXT(content) / IMAGE(imageUrl) / TRANSACTION(transactionCard) / SHOULD_I_BUY(shouldIBuy) /
 * MONTHLY_RECAP(monthlyRecap) / GROUP_CREATED · MEMBER_JOINED · MEMBER_LEFT(system, sender 없음).
 * 보낸 사람이 탈퇴한 TEXT · IMAGE · MONTHLY_RECAP 은 deleted=true 이고 내용 필드를 모두 비운다 ("삭제된 메시지예요").
 */
public record ChatMessageResponse(
        @Schema(description = "메시지 id", example = "120")
        Long id,
        @Schema(description = "메시지 종류", example = "TEXT")
        MessageType type,
        @Schema(description = "보낸 사람 (시스템 메시지는 null)", nullable = true)
        ChatSenderResponse sender,
        @Schema(description = "내가 보낸 메시지인지 (시스템 메시지는 false)", example = "true")
        boolean isMine,
        @Schema(description = "삭제된 메시지인지 (보낸 사람이 탈퇴한 TEXT · IMAGE · MONTHLY_RECAP, 내용 필드는 모두 null)",
                example = "false")
        boolean deleted,
        @Schema(description = "TEXT 내용", nullable = true)
        String content,
        @Schema(description = "IMAGE 사진", nullable = true)
        String imageUrl,
        @Schema(description = "TRANSACTION 카드", nullable = true)
        TransactionCardResponse transactionCard,
        @Schema(description = "SHOULD_I_BUY 카드", nullable = true)
        ShouldIBuyCardResponse shouldIBuy,
        @Schema(description = "MONTHLY_RECAP 카드", nullable = true)
        MonthlyRecapCardResponse monthlyRecap,
        @Schema(description = "시스템 메시지 재료", nullable = true)
        SystemMessageResponse system,
        @Schema(description = "보낸 시각 (한국 시간)")
        LocalDateTime createdAt
) {

    /** 받는 사람 기준으로 isMine 만 바꾼 복사본 (실시간 전송은 본문을 한 번만 만들고 받는 사람마다 이것만 바꾼다) */
    public ChatMessageResponse forViewer(Long viewerId) {
        boolean mine = sender != null && sender.memberId().equals(viewerId);
        return new ChatMessageResponse(id, type, sender, mine, deleted, content, imageUrl, transactionCard, shouldIBuy,
                monthlyRecap, system, createdAt);
    }
}
