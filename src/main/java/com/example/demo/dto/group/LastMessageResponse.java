package com.example.demo.dto.group;

import com.example.demo.entity.group.ChatMessage;
import com.example.demo.entity.group.MessageType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

/**
 * 채팅 목록의 마지막 메시지 미리보기. content 는 조회 시점에 다시 만든다 (ChatMessageAssembler.previews):
 * TEXT 내용 / 소비 공유 "남은 첫 내역 외 N건" / 살까말까 지금 제목. 삭제돼서 남은 게 없거나 시스템 · 사진 · 월말결산이면 null 이고,
 * 문구는 type 과 senderNickname 으로 만든다.
 */
public record LastMessageResponse(
        @Schema(description = "메시지 id", example = "120")
        Long id,
        @Schema(description = "메시지 종류", example = "TEXT")
        MessageType type,
        @Schema(description = "미리보기 (시스템 메시지 · 사진 · 월말결산, 삭제된 내역 · 살까말까는 null)", example = "오늘 학식 먹었어",
                nullable = true)
        String content,
        @Schema(description = "보낸 사람 id", example = "7")
        Long senderId,
        @Schema(description = "보낸 사람 닉네임", example = "뭉치")
        String senderNickname,
        @Schema(description = "보낸 시각")
        LocalDateTime createdAt
) {

    public static LastMessageResponse of(ChatMessage message, String preview) {
        return new LastMessageResponse(message.getId(), message.getType(), preview,
                message.getSender().getId(), message.getSender().displayNickname(), message.getCreatedAt());
    }
}
