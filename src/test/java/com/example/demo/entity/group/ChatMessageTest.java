package com.example.demo.entity.group;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.Provider;
import java.time.LocalDate;
import java.time.YearMonth;
import org.junit.jupiter.api.Test;

class ChatMessageTest {

    private final GroupRoom group = GroupRoom.create("절약방", null, "SAVE4821");
    private final Member member = Member.create(Provider.KAKAO, "kakao-1", "회원", null);

    @Test
    void 월말결산_공유는_그_달_1일과_아낀_금액을_저장한다() {
        ChatMessage message = ChatMessage.shareMonthlyRecap(group, member, YearMonth.of(2026, 12), 52000L);

        assertThat(message.getType()).isEqualTo(MessageType.MONTHLY_RECAP);
        assertThat(message.getRecapMonth()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(message.getRecapSavedAmount()).isEqualTo(52000L);
    }

    @Test
    void 시스템_메시지는_보낸_사람만_있고_내용은_없다() {
        assertThat(ChatMessage.groupCreated(group, member).getType()).isEqualTo(MessageType.GROUP_CREATED);
        assertThat(ChatMessage.memberJoined(group, member).getType()).isEqualTo(MessageType.MEMBER_JOINED);
        ChatMessage left = ChatMessage.memberLeft(group, member);

        assertThat(left.getType()).isEqualTo(MessageType.MEMBER_LEFT);
        assertThat(left.getType().isSystem()).isTrue();
        assertThat(left.getSender()).isSameAs(member);
        assertThat(left.getContent()).isNull();
        assertThat(left.getRecapMonth()).isNull();
    }

    @Test
    void 일반_메시지는_시스템_메시지가_아니다() {
        assertThat(MessageType.TEXT.isSystem()).isFalse();
        assertThat(MessageType.MONTHLY_RECAP.isSystem()).isFalse();
    }
}
