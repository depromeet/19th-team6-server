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

    @Enumerated(EnumType.STRING)
    @Column(name = "vote_type", nullable = false, length = 10)
    private VoteType voteType;

    private AskVote(Ask ask, Member member, VoteType voteType) {
        this.ask = ask;
        this.member = member;
        this.voteType = voteType;
    }

    public static AskVote create(Ask ask, Member member, VoteType voteType) {
        return new AskVote(ask, member, voteType);
    }

    /**
     * 재투표. 이전 값과 같으면 false (카운트 변경 불필요).
     * 카운트 캐시(-1 / +1)는 Repository 조건부 UPDATE 로 처리한다.
     */
    public boolean change(VoteType voteType) {
        if (this.voteType == voteType) {
            return false;
        }
        this.voteType = voteType;
        return true;
    }
}
