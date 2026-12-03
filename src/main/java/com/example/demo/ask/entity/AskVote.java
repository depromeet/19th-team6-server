package com.example.demo.ask.entity;

import com.example.demo.global.entity.BaseTimeEntity;
import com.example.demo.member.entity.Member;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 살까말까 투표 (1인 1표). 재투표는 change() 로 바꾸고 updated_at 이 갱신된다.
 * BUY_OR_NOT 은 voteType, CHOICE 는 option 중 하나만 채운다.
 */
@Getter
@Entity
@Table(
        name = "ask_vote",
        uniqueConstraints = @UniqueConstraint(name = "uk_vote_ask_member", columnNames = {"ask_id", "member_id"})
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AskVote extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ask_id", nullable = false)
    private Ask ask;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    /** BUY_OR_NOT 투표 */
    @Enumerated(EnumType.STRING)
    @Column(name = "vote_type", length = 10)
    private VoteType voteType;

    /** CHOICE 투표 */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "option_id")
    private AskOption option;

    private AskVote(Ask ask, Member member, VoteType voteType, AskOption option) {
        this.ask = ask;
        this.member = member;
        this.voteType = voteType;
        this.option = option;
    }

    /** 살까 말까: 사 / 사지마 */
    public static AskVote buyOrNot(Ask ask, Member member, VoteType voteType) {
        if (ask.isChoice()) {
            throw new IllegalArgumentException("'뭐 살까' 는 선택지로 투표해야 합니다.");
        }
        return new AskVote(ask, member, voteType, null);
    }

    /** 뭐 살까: 선택지 */
    public static AskVote choice(Ask ask, Member member, AskOption option) {
        validateChoice(ask, option);
        return new AskVote(ask, member, null, option);
    }

    /**
     * 재투표 (BUY_OR_NOT). 이전 값과 같으면 false (카운트 변경 불필요).
     * 카운트 캐시(-1 / +1)는 Repository 조건부 UPDATE 로 처리한다.
     */
    public boolean change(VoteType voteType) {
        if (ask.isChoice()) {
            throw new IllegalArgumentException("'뭐 살까' 는 선택지로 투표해야 합니다.");
        }
        if (this.voteType == voteType) {
            return false;
        }
        this.voteType = voteType;
        return true;
    }

    /** 재투표 (CHOICE). 이전 선택지와 같으면 false. */
    public boolean change(AskOption option) {
        validateChoice(ask, option);
        if (this.option.getId().equals(option.getId())) {
            return false;
        }
        this.option = option;
        return true;
    }

    private static void validateChoice(Ask ask, AskOption option) {
        if (!ask.isChoice()) {
            throw new IllegalArgumentException("'살까 말까' 는 사 / 사지마로 투표해야 합니다.");
        }
        if (option == null || !option.belongsTo(ask)) {
            throw new IllegalArgumentException("이 살까말까의 선택지가 아닙니다.");
        }
    }
}
