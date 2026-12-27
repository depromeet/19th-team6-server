package com.example.demo.entity.feedback;

import com.example.demo.entity.member.Member;
import com.example.demo.global.entity.BaseCreatedTimeEntity;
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
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 마이 탭 의견 보내기. 조회 API 없이 DB 에서 직접 본다. */
@Getter
@Entity
@Table(name = "feedback")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Feedback extends BaseCreatedTimeEntity {

    public static final int MAX_CONTENT_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false)
    private Member member;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private FeedbackType type;

    @Column(nullable = false, length = MAX_CONTENT_LENGTH)
    private String content;

    private Feedback(Member member, FeedbackType type, String content) {
        this.member = member;
        this.type = type;
        this.content = content;
    }

    public static Feedback create(Member member, FeedbackType type, String content) {
        return new Feedback(member,
                Objects.requireNonNull(type, "의견 종류는 필수입니다."),
                Objects.requireNonNull(content, "의견 내용은 필수입니다."));
    }
}
