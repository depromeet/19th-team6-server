package com.example.demo.service.group;

import com.example.demo.dto.group.ExpenseRankResponse;
import com.example.demo.dto.group.ExpenseRankingResponse;
import com.example.demo.dto.group.GroupDailyExpenseResponse;
import com.example.demo.dto.group.GroupMemberExpenseResponse;
import com.example.demo.entity.group.GroupMember;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.transaction.DailySummary;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.exception.CommonErrorCode;
import com.example.demo.repository.group.GroupMemberRepository;
import com.example.demo.repository.transaction.DailySummaryRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 그룹 서랍의 소비내역(날짜별 멤버 지출)과 어제의 소비왕.
 * <ul>
 *     <li>일일소비 자동 업데이트(dailyShareEnabled)를 끈 멤버는 뺀다.</li>
 *     <li>멤버가 들어오기 전 날짜의 지출은 뺀다 (들어온 날은 포함).</li>
 *     <li>날짜는 Clock(Asia/Seoul) 기준. 합계는 DailySummary 를 쓴다 (행이 없으면 기록 없음).</li>
 * </ul>
 * 쿼리는 멤버 확인 + 멤버 목록 + 요약 1번이라 멤버 수 · 기간과 상관없이 일정하다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class GroupExpenseService {

    static final int MAX_DAYS = 31;
    static final int MAX_RANKING_SIZE = 9;

    private final GroupMemberValidator groupMemberValidator;
    private final GroupMemberRepository groupMemberRepository;
    private final DailySummaryRepository dailySummaryRepository;
    private final Clock clock;

    /** from ~ to 날짜별 멤버 지출 (최신 날짜순). 미래 날짜, from > to, 31일 초과는 400. */
    public List<GroupDailyExpenseResponse> getDailyExpenses(Long groupId, Long viewerId, LocalDate from, LocalDate to) {
        groupMemberValidator.validateMember(groupId, viewerId);
        LocalDate today = LocalDate.now(clock);
        validateRange(from, to, today);

        List<GroupMember> members = sharingMembers(groupId);
        Map<SummaryKey, DailySummary> summaries = summaries(members, from, to);

        List<GroupDailyExpenseResponse> days = new ArrayList<>();
        for (LocalDate date = to; !date.isBefore(from); date = date.minusDays(1)) {
            LocalDate day = date;
            List<GroupMemberExpenseResponse> dayMembers = members.stream()
                    .filter(gm -> joinedBy(gm, day))
                    .map(gm -> toExpense(gm, summaries.get(new SummaryKey(gm.getMember().getId(), day)), viewerId))
                    .sorted(Comparator.comparing(GroupMemberExpenseResponse::recorded).reversed()
                            .thenComparing(Comparator.comparingLong(GroupMemberExpenseResponse::expense).reversed())
                            .thenComparing(GroupMemberExpenseResponse::memberId))
                    .toList();
            days.add(new GroupDailyExpenseResponse(day, day.equals(today), dayMembers));
        }
        return days;
    }

    /** 어제 지출 순위. 0원은 빼고 최대 9명, 동점은 같은 순위(1, 1, 3), 동점끼리는 memberId 순. */
    public ExpenseRankingResponse getYesterdayRanking(Long groupId, Long viewerId) {
        groupMemberValidator.validateMember(groupId, viewerId);
        LocalDate yesterday = LocalDate.now(clock).minusDays(1);

        List<GroupMember> members = sharingMembers(groupId).stream()
                .filter(gm -> joinedBy(gm, yesterday))
                .toList();
        Map<SummaryKey, DailySummary> summaries = summaries(members, yesterday, yesterday);

        record Spent(Member member, long expense) {
        }
        List<Spent> spent = members.stream()
                .map(gm -> {
                    DailySummary summary = summaries.get(new SummaryKey(gm.getMember().getId(), yesterday));
                    return new Spent(gm.getMember(), summary == null ? 0L : summary.getExpense());
                })
                .filter(s -> s.expense() > 0)
                .sorted(Comparator.comparingLong(Spent::expense).reversed()
                        .thenComparing(s -> s.member().getId()))
                .limit(MAX_RANKING_SIZE)
                .toList();

        List<ExpenseRankResponse> rankings = new ArrayList<>();
        for (int i = 0; i < spent.size(); i++) {
            Spent s = spent.get(i);
            int rank = i > 0 && spent.get(i - 1).expense() == s.expense() ? rankings.get(i - 1).rank() : i + 1;
            Member member = s.member();
            rankings.add(new ExpenseRankResponse(rank, member.getId(), member.displayNickname(),
                    member.getProfileImageUrl(), member.getId().equals(viewerId), s.expense()));
        }
        return new ExpenseRankingResponse(yesterday, rankings);
    }

    private void validateRange(LocalDate from, LocalDate to, LocalDate today) {
        if (from.isAfter(to)) {
            throw new BusinessException(CommonErrorCode.INVALID_INPUT_VALUE, "from 은 to 보다 늦을 수 없어요.");
        }
        if (to.isAfter(today)) {
            throw new BusinessException(CommonErrorCode.INVALID_INPUT_VALUE, "미래 날짜는 조회할 수 없어요.");
        }
        if (ChronoUnit.DAYS.between(from, to) + 1 > MAX_DAYS) {
            throw new BusinessException(CommonErrorCode.INVALID_INPUT_VALUE,
                    "기간은 최대 " + MAX_DAYS + "일까지 조회할 수 있어요.");
        }
    }

    /** 일일소비 공유를 켠 멤버 (회원 정보 포함) */
    private List<GroupMember> sharingMembers(Long groupId) {
        return groupMemberRepository.findAllWithMemberByGroupId(groupId).stream()
                .filter(GroupMember::isDailyShareEnabled)
                .toList();
    }

    private Map<SummaryKey, DailySummary> summaries(List<GroupMember> members, LocalDate from, LocalDate to) {
        if (members.isEmpty()) {
            return Map.of();
        }
        List<Long> memberIds = members.stream().map(gm -> gm.getMember().getId()).toList();
        Map<SummaryKey, DailySummary> result = new HashMap<>();
        for (DailySummary summary : dailySummaryRepository.findAllByMemberIdsAndDateBetween(memberIds, from, to)) {
            result.put(new SummaryKey(summary.getMember().getId(), summary.getDate()), summary);
        }
        return result;
    }

    /** 들어온 날부터 포함 */
    private static boolean joinedBy(GroupMember groupMember, LocalDate date) {
        return groupMember.getJoinedAt() == null || !groupMember.getJoinedAt().toLocalDate().isAfter(date);
    }

    private static GroupMemberExpenseResponse toExpense(GroupMember groupMember, DailySummary summary, Long viewerId) {
        Member member = groupMember.getMember();
        long expense = summary == null ? 0L : summary.getExpense();
        boolean recorded = summary != null && (summary.getExpense() > 0 || summary.getIncome() > 0);
        return new GroupMemberExpenseResponse(member.getId(), member.displayNickname(), member.getProfileImageUrl(),
                member.getId().equals(viewerId), expense, recorded);
    }

    private record SummaryKey(Long memberId, LocalDate date) {
    }
}
