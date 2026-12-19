package com.example.demo.dto.group;

import com.example.demo.entity.group.MessageType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

/**
 * 채팅 메시지. type 에 맞는 필드만 채운다:
 * TEXT(content) / IMAGE(imageUrl) / TRANSACTION(transactionCard) / SHOULD_I_BUY(shouldIBuy) /
 * MONTHLY_RECAP(monthlyRecap) / GROUP_CREATED · MEMBER_JOINED · MEMBER_LEFT(system, sender 없음).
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
}
