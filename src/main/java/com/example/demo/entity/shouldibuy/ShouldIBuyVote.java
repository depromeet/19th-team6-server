package com.example.demo.entity.shouldibuy;

import com.example.demo.global.entity.BaseTimeEntity;
import com.example.demo.entity.member.Member;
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
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 살까말까 투표 (1인 1표). 재투표는 change() 로 바꾸고 updated_at 이 갱신된다.
 * BUY_OR_NOT 은 voteType, CHOICE 는 product 중 하나만 채운다.
 * 작성자 본인 · 마감된 살까말까에는 투표할 수 없다 (ShouldIBuyPost.validateVotable).
 */
@Getter
@Entity
@Table(
        name = "should_i_buy_vote",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_vote_should_i_buy_post_member",
                columnNames = {"should_i_buy_post_id", "member_id"}
        )
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ShouldIBuyVote extends BaseTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "should_i_buy_post_id", nullable = false)
    private ShouldIBuyPost shouldIBuyPost;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    /** BUY_OR_NOT 투표 */
    @Enumerated(EnumType.STRING)
    @Column(name = "vote_type", length = 10)
    private VoteType voteType;

    /** CHOICE 투표 */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id")
    private ShouldIBuyProduct product;

    private ShouldIBuyVote(ShouldIBuyPost shouldIBuyPost, Member member, VoteType voteType, ShouldIBuyProduct product) {
        this.shouldIBuyPost = shouldIBuyPost;
        this.member = member;
        this.voteType = voteType;
        this.product = product;
    }

    /** 살까 말까: 사 / 사지마. now 는 Clock(Asia/Seoul) 기준 시각 */
    public static ShouldIBuyVote buyOrNot(ShouldIBuyPost shouldIBuyPost, Member member, VoteType voteType,
                                          LocalDateTime now) {
        if (shouldIBuyPost.isChoice()) {
            throw new IllegalArgumentException("'뭐 살까' 는 선택지로 투표해야 합니다.");
        }
        shouldIBuyPost.validateVotable(member.getId(), now);
        return new ShouldIBuyVote(shouldIBuyPost, member, voteType, null);
    }

    /** 뭐 살까: 선택지. now 는 Clock(Asia/Seoul) 기준 시각 */
    public static ShouldIBuyVote choice(ShouldIBuyPost shouldIBuyPost, Member member, ShouldIBuyProduct product,
                                        LocalDateTime now) {
        validateChoice(shouldIBuyPost, product);
        shouldIBuyPost.validateVotable(member.getId(), now);
        return new ShouldIBuyVote(shouldIBuyPost, member, null, product);
    }

    /**
     * 재투표 (BUY_OR_NOT). 이전 값과 같으면 false (카운트 변경 · 시스템 댓글 불필요).
     * 카운트 캐시(-1 / +1)는 Repository 조건부 UPDATE 로 처리한다.
     */
    public boolean change(VoteType voteType, LocalDateTime now) {
        if (shouldIBuyPost.isChoice()) {
            throw new IllegalArgumentException("'뭐 살까' 는 선택지로 투표해야 합니다.");
        }
        shouldIBuyPost.validateVotable(member.getId(), now);
        if (this.voteType == voteType) {
            return false;
        }
        this.voteType = voteType;
        return true;
    }

    /** 재투표 (CHOICE). 이전 선택지와 같으면 false. */
    public boolean change(ShouldIBuyProduct product, LocalDateTime now) {
        validateChoice(shouldIBuyPost, product);
        shouldIBuyPost.validateVotable(member.getId(), now);
        if (this.product.getId().equals(product.getId())) {
            return false;
        }
        this.product = product;
        return true;
    }

    private static void validateChoice(ShouldIBuyPost shouldIBuyPost, ShouldIBuyProduct product) {
        if (!shouldIBuyPost.isChoice()) {
            throw new IllegalArgumentException("'살까 말까' 는 사 / 사지마로 투표해야 합니다.");
        }
        if (product == null || !product.belongsTo(shouldIBuyPost)) {
            throw new IllegalArgumentException("이 살까말까의 선택지가 아닙니다.");
        }
    }
}
