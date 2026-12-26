package com.example.demo.entity.community;

import com.example.demo.entity.member.Member;
import com.example.demo.global.entity.BaseCreatedTimeEntity;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 커뮤니티 글 북마크 (회원당 글 1번). 내 북마크 목록은 북마크한 시각(created_at, id) 내림차순.
 * 글이 삭제돼도 행은 남지만 목록에서는 빠진다.
 */
@Getter
@Entity
@Table(
        name = "community_bookmark",
        uniqueConstraints = @UniqueConstraint(name = "uk_community_bookmark_member_post",
                columnNames = {"member_id", "post_id"}),
        indexes = @Index(name = "idx_community_bookmark_member_created", columnList = "member_id, created_at, id")
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CommunityBookmark extends BaseCreatedTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "post_id", nullable = false)
    private CommunityPost post;

    private CommunityBookmark(Member member, CommunityPost post) {
        this.member = member;
        this.post = post;
    }

    public static CommunityBookmark create(Member member, CommunityPost post) {
        return new CommunityBookmark(member, post);
    }
}
