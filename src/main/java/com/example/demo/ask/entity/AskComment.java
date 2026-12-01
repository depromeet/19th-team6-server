package com.example.demo.ask.entity;

import com.example.demo.global.entity.BaseCreatedTimeEntity;
import com.example.demo.member.entity.Member;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLRestriction;

@Getter
@Entity
@Table(
        name = "ask_comment",
        indexes = @Index(name = "idx_comment_ask", columnList = "ask_id, id")
)
@SQLRestriction("deleted_at IS NULL")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AskComment extends BaseCreatedTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ask_id", nullable = false)
    private Ask ask;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Column(nullable = false, length = 500)
    private String content;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    private AskComment(Ask ask, Member member, String content) {
        this.ask = ask;
        this.member = member;
        this.content = content;
    }

    public static AskComment create(Ask ask, Member member, String content) {
        return new AskComment(ask, member, content);
    }

    public void delete() {
        this.deletedAt = LocalDateTime.now();
    }

    public boolean isWriter(Long memberId) {
        return member.getId().equals(memberId);
    }
}
