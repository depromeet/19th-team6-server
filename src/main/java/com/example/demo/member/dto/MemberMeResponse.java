package com.example.demo.member.dto;

import com.example.demo.member.entity.Member;

public record MemberMeResponse(
        Long memberId,
        String nickname
) {

    public static MemberMeResponse from(Member member) {
        return new MemberMeResponse(member.getId(), member.getNickname());
    }
}
