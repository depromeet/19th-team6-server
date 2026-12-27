package com.example.demo.entity.withdrawal;

import com.example.demo.global.entity.BaseCreatedTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 탈퇴 사유. 회원과 연결하지 않고(member_id 없음) 사유 통계용으로만 남긴다. 조회 API 없이 DB 에서 직접 본다.
 * 고른 사유는 enum 이름을 쉼표로 이어 저장한다 (고르지 않았으면 빈 문자열).
 */
@Getter
@Entity
@Table(name = "withdrawal_reason")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class WithdrawalReason extends BaseCreatedTimeEntity {

    public static final int MAX_CONTENT_LENGTH = 500;

    private static final String DELIMITER = ",";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 예: "TOO_TEDIOUS,OTHER_APP" */
    @Column(nullable = false, length = 100)
    private String reasons;

    @Column(length = MAX_CONTENT_LENGTH)
    private String content;

    private WithdrawalReason(String reasons, String content) {
        this.reasons = reasons;
        this.content = content;
    }

    /** 사유는 중복을 빼고 enum 순서대로 저장한다. 내용이 비어 있으면 null. */
    public static WithdrawalReason create(Collection<WithdrawalReasonType> reasons, String content) {
        String joined = reasons == null ? "" : reasons.stream()
                .distinct()
                .sorted()
                .map(Enum::name)
                .collect(Collectors.joining(DELIMITER));
        return new WithdrawalReason(joined, content == null || content.isBlank() ? null : content.strip());
    }

    public List<WithdrawalReasonType> reasonTypes() {
        if (reasons.isEmpty()) {
            return List.of();
        }
        return Arrays.stream(reasons.split(DELIMITER)).map(WithdrawalReasonType::valueOf).toList();
    }
}
