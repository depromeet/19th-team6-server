package com.example.demo.service.transaction;

import com.example.demo.entity.transaction.TransactionType;
import com.example.demo.repository.transaction.DailySummaryRepository;
import com.example.demo.repository.transaction.MonthlySummaryRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 내역 등록 / 수정 / 삭제 시 DailySummary · MonthlySummary 합계를 갱신한다.
 * 합계는 엔티티에서 읽고 더하지 않고 {@code UPDATE ... SET x = x + :n} 으로 DB 에서 원자적으로 더한다.
 * 내역 저장과 같은 트랜잭션에서 호출해야 한다 (MANDATORY).
 */
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class SummaryService {

    private final DailySummaryRepository dailySummaryRepository;
    private final MonthlySummaryRepository monthlySummaryRepository;
    private final SummaryRowCreator summaryRowCreator;
    private final Clock clock;

    /**
     * @param amount 더할 금액. 차감은 음수
     */
    public void add(Long memberId, LocalDate date, TransactionType type, long amount) {
        if (amount == 0) {
            return;
        }
        long expense = type == TransactionType.EXPENSE ? amount : 0L;
        long income = type == TransactionType.INCOME ? amount : 0L;
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate month = YearMonth.from(date).atDay(1);

        // 존재 확인은 잠금 없는 일반 SELECT 로 한다. (행이 없는 상태에서 UPDATE 부터 하면 MySQL 이 gap lock 을 잡아
        // REQUIRES_NEW 트랜잭션의 INSERT 가 바깥 트랜잭션을 기다리며 멈출 수 있다)
        if (!dailySummaryRepository.existsByMemberIdAndDate(memberId, date)) {
            createIgnoringDuplicate(() -> summaryRowCreator.createDaily(memberId, date));
        }
        ensureMonthly(memberId, YearMonth.from(date));

        int dailyUpdated = dailySummaryRepository.addAmounts(memberId, date, expense, income, now);
        int monthlyUpdated = monthlySummaryRepository.addAmounts(memberId, month, expense, income, now);
        if (dailyUpdated != 1 || monthlyUpdated != 1) {
            throw new IllegalStateException("요약 행 갱신 실패: daily=" + dailyUpdated + ", monthly=" + monthlyUpdated);
        }
    }

    /** 그 달 MonthlySummary 행이 없으면 만든다 (새 달은 직전 달 목표를 이어받음). 목표 설정에서도 쓴다. */
    public void ensureMonthly(Long memberId, YearMonth yearMonth) {
        if (!monthlySummaryRepository.existsByMemberIdAndMonth(memberId, yearMonth.atDay(1))) {
            createIgnoringDuplicate(() -> summaryRowCreator.createMonthly(memberId, yearMonth));
        }
    }

    private void createIgnoringDuplicate(Runnable creation) {
        try {
            creation.run();
        } catch (DataIntegrityViolationException e) {
            // 동시 요청이 먼저 만들었다 → 그 행에 더하면 된다
        }
    }
}
