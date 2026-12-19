package com.example.demo.service.transaction;

import com.example.demo.entity.member.Member;
import com.example.demo.entity.transaction.DailySummary;
import com.example.demo.entity.transaction.MonthlySummary;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.repository.transaction.DailySummaryRepository;
import com.example.demo.repository.transaction.MonthlySummaryRepository;
import java.time.LocalDate;
import java.time.YearMonth;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 요약 행(DailySummary / MonthlySummary)을 별도 트랜잭션에서 만든다.
 * <p>
 * 같은 날의 첫 기록이 동시에 들어오면 둘 다 INSERT 를 시도해 유니크 제약에 걸린다.
 * 같은 트랜잭션에서 INSERT 가 실패하면 바깥 트랜잭션(내역 저장)까지 롤백되므로, INSERT 만 REQUIRES_NEW 로 분리하고
 * 호출부({@link SummaryService})는 유니크 충돌을 "이미 다른 요청이 만들었음"으로 보고 무시한다.
 * (같은 클래스 내부 호출은 프록시를 거치지 않아 별도 빈으로 분리)
 */
@Component
@RequiredArgsConstructor
public class SummaryRowCreator {

    private final MemberRepository memberRepository;
    private final DailySummaryRepository dailySummaryRepository;
    private final MonthlySummaryRepository monthlySummaryRepository;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void createDaily(Long memberId, LocalDate date) {
        Member member = memberRepository.getReferenceById(memberId);
        dailySummaryRepository.saveAndFlush(DailySummary.create(member, date));
    }

    /** 새 달은 가장 최근 달의 목표를 이어받는다. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void createMonthly(Long memberId, YearMonth yearMonth) {
        MonthlySummary summary = monthlySummaryRepository
                .findFirstByMemberIdAndMonthBeforeOrderByMonthDesc(memberId, yearMonth.atDay(1))
                .map(previous -> MonthlySummary.createFollowing(previous, yearMonth))
                .orElseGet(() -> MonthlySummary.create(memberRepository.getReferenceById(memberId), yearMonth));
        monthlySummaryRepository.saveAndFlush(summary);
    }
}
