package com.example.demo.dto.group;

import com.example.demo.entity.group.ChatMessage;
import com.example.demo.entity.group.MessageType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

/** 채팅 목록의 마지막 메시지 미리보기. 시스템 메시지는 content 가 null 이라 type 과 senderNickname 으로 문구를 만든다. */
public record LastMessageResponse(
        @Schema(description = "메시지 id", example = "120")
        Long id,
        @Schema(description = "메시지 종류", example = "TEXT")
        MessageType type,
        @Schema(description = "미리보기 (시스템 메시지 · 사진 · 월말결산은 null)", example = "오늘 학식 먹었어", nullable = true)
        String content,
        @Schema(description = "보낸 사람 id", example = "7")
        Long senderId,
        @Schema(description = "보낸 사람 닉네임", example = "뭉치")
        String senderNickname,
        @Schema(description = "보낸 시각")
        LocalDateTime createdAt
) {

    public static LastMessageResponse from(ChatMessage message) {
        return new LastMessageResponse(message.getId(), message.getType(), message.getContent(),
                message.getSender().getId(), message.getSender().getNickname(), message.getCreatedAt());
    }
}
