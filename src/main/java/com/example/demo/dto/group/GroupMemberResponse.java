package com.example.demo.dto.group;

import com.example.demo.entity.group.GroupMember;
import com.example.demo.entity.member.Member;
import io.swagger.v3.oas.annotations.media.Schema;

public record GroupMemberResponse(
        @Schema(description = "회원 id", example = "7")
        Long memberId,
        @Schema(description = "닉네임", example = "뭉치")
        String nickname,
        @Schema(description = "프로필 이미지", example = "https://cdn.example.com/profile.png", nullable = true)
        String profileImageUrl,
        @Schema(description = "나인지", example = "true")
        boolean isMe
) {

    public static GroupMemberResponse of(GroupMember groupMember, Long viewerId) {
        Member member = groupMember.getMember();
        return new GroupMemberResponse(member.getId(), member.displayNickname(), member.getProfileImageUrl(),
                member.getId().equals(viewerId));
    }
}
