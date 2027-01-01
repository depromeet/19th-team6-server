package com.example.demo.service.transaction;

import com.example.demo.dto.transaction.MonthlyTransactionsResponse;
import com.example.demo.dto.transaction.RecentTransactionResponse;
import com.example.demo.dto.transaction.SharedGroupResponse;
import com.example.demo.dto.transaction.TransactionRequest;
import com.example.demo.dto.transaction.TransactionResponse;
import com.example.demo.dto.transaction.TransactionUpdateRequest;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.transaction.MonthlySummary;
import com.example.demo.entity.transaction.Transaction;
import com.example.demo.entity.transaction.TransactionCategory;
import com.example.demo.entity.transaction.TransactionType;
import com.example.demo.exception.transaction.TransactionErrorCode;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.exception.CommonErrorCode;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.repository.transaction.MonthlySummaryRepository;
import com.example.demo.repository.transaction.TransactionRepository;
import com.example.demo.repository.transaction.SharedGroupRow;
import com.example.demo.repository.transaction.TransactionShareRepository;
import com.example.demo.service.group.ChatMessageService;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class TransactionService {

    /** 이전 소비내역 최대 개수 */
    public static final int MAX_RECENT_LIMIT = 14;

    private final TransactionRepository transactionRepository;
    private final MonthlySummaryRepository monthlySummaryRepository;
    private final MemberRepository memberRepository;
    private final CategoryService categoryService;
    private final SummaryService summaryService;
    private final TransactionShareRepository transactionShareRepository;
    private final ChatMessageService chatMessageService;

    public TransactionResponse create(Long memberId, TransactionRequest request) {
        return TransactionResponse.from(record(memberId, request.type(), request.categoryId(), request.content(),
                request.amount(), request.date()));
    }

    /** 한 트랜잭션으로 처리해 하나라도 실패하면 전부 롤백된다. */
    public List<TransactionResponse> createAll(Long memberId, List<TransactionRequest> requests) {
        return requests.stream()
                .map(request -> create(memberId, request))
                .toList();
    }

    /**
     * 내역을 저장하고 합계에 더한다. 즐겨찾기로 바로 기록할 때도 쓴다.
     */
    public Transaction record(Long memberId, TransactionType type, Long categoryId, String content, int amount,
                              LocalDate date) {
        validateContent(content);
        TransactionCategory category = getCategoryOfType(memberId, categoryId, type);
        Member member = memberRepository.getReferenceById(memberId);

        Transaction transaction = transactionRepository.save(
                Transaction.create(member, category, content, amount, date));
        summaryService.add(memberId, date, transaction.getType(), amount);
        return transaction;
    }

    /**
     * 이전 날짜 · 타입의 합계에서 빼고 새 날짜 · 타입의 합계에 더한다 (다른 달로 옮겨도 각 달 합계가 맞게).
     * groupIds 가 null 이면 공유 그룹은 그대로, 아니면 그 목록으로 바꾼다 (ChatMessageService.replaceTransactionShares).
     */
    public TransactionResponse update(Long memberId, Long transactionId, TransactionUpdateRequest request) {
        Transaction transaction = getOwnTransaction(memberId, transactionId);
        validateContent(request.content());
        TransactionCategory category = getCategoryOfType(memberId, request.categoryId(), request.type());

        LocalDate oldDate = transaction.getDate();
        TransactionType oldType = transaction.getType();
        int oldAmount = transaction.getAmount();

        transaction.update(category, request.content(), request.amount(), request.date());

        if (oldDate.equals(transaction.getDate()) && oldType == transaction.getType()) {
            summaryService.add(memberId, oldDate, oldType, (long) transaction.getAmount() - oldAmount);
        } else {
            summaryService.add(memberId, oldDate, oldType, -oldAmount);
            summaryService.add(memberId, transaction.getDate(), transaction.getType(), transaction.getAmount());
        }
        if (request.groupIds() != null) {
            chatMessageService.replaceTransactionShares(memberId, transaction, request.groupIds());
        }
        return TransactionResponse.from(transaction,
                sharedGroupsOf(memberId, List.of(transactionId)).getOrDefault(transactionId, List.of()));
    }

    public void delete(Long memberId, Long transactionId) {
        Transaction transaction = getOwnTransaction(memberId, transactionId);
        transaction.delete();
        summaryService.add(memberId, transaction.getDate(), transaction.getType(), -transaction.getAmount());
    }

    @Transactional(readOnly = true)
    public MonthlyTransactionsResponse getMonthly(Long memberId, YearMonth yearMonth) {
        LocalDate start = yearMonth.atDay(1);
        LocalDate end = yearMonth.atEndOfMonth();
        List<Transaction> found = transactionRepository
                .findAllByMemberIdAndDateBetweenOrderByDateDescIdDesc(memberId, start, end);
        Map<Long, List<SharedGroupResponse>> sharedGroups =
                sharedGroupsOf(memberId, found.stream().map(Transaction::getId).toList());
        List<TransactionResponse> transactions = found.stream()
                .map(t -> TransactionResponse.from(t, sharedGroups.getOrDefault(t.getId(), List.of())))
                .toList();
        Optional<MonthlySummary> summary = monthlySummaryRepository.findByMemberIdAndMonth(memberId, start);
        return new MonthlyTransactionsResponse(
                yearMonth,
                summary.map(MonthlySummary::getTotalExpense).orElse(0L),
                summary.map(MonthlySummary::getTotalIncome).orElse(0L),
                transactions
        );
    }

    /**
     * 내역 추가 화면의 이전 소비내역: 이 카테고리의 내 내역을 (내용, 금액)이 같으면 하나로 합쳐 최근에 쓴 것부터 limit 개.
     * 카테고리는 내역 등록과 같은 규칙으로 확인한다 (없으면 T003, 다른 회원 것이면 T004).
     */
    @Transactional(readOnly = true)
    public List<RecentTransactionResponse> getRecent(Long memberId, Long categoryId, int limit) {
        if (limit < 1 || limit > MAX_RECENT_LIMIT) {
            throw new BusinessException(CommonErrorCode.INVALID_INPUT_VALUE,
                    "limit 은 1~" + MAX_RECENT_LIMIT + " 사이로 보내 주세요.");
        }
        categoryService.getUsableCategory(memberId, categoryId);
        return transactionRepository.findRecentByCategory(memberId, categoryId, PageRequest.of(0, limit))
                .stream()
                .map(RecentTransactionResponse::from)
                .toList();
    }

    /** 내역 id → 공유된 그룹 (지금 내가 속한 그룹만, 그룹 id 순). 내역 수와 상관없이 쿼리 1번. */
    private Map<Long, List<SharedGroupResponse>> sharedGroupsOf(Long memberId, Collection<Long> transactionIds) {
        if (transactionIds.isEmpty()) {
            return Map.of();
        }
        return transactionShareRepository.findSharedGroupsOfMember(memberId, transactionIds).stream()
                .collect(Collectors.groupingBy(SharedGroupRow::transactionId,
                        Collectors.mapping(SharedGroupResponse::from, Collectors.toList())));
    }

    Transaction getOwnTransaction(Long memberId, Long transactionId) {
        Transaction transaction = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new BusinessException(TransactionErrorCode.TRANSACTION_NOT_FOUND));
        if (!transaction.isOwner(memberId)) {
            throw new BusinessException(TransactionErrorCode.TRANSACTION_ACCESS_DENIED);
        }
        return transaction;
    }

    private TransactionCategory getCategoryOfType(Long memberId, Long categoryId, TransactionType type) {
        TransactionCategory category = categoryService.getUsableCategory(memberId, categoryId);
        if (category.getType() != type) {
            throw new BusinessException(TransactionErrorCode.CATEGORY_TYPE_MISMATCH);
        }
        return category;
    }

    /**
     * DB VARCHAR(20) 과 같이 코드 포인트 기준으로 센다 (이모지 1자). 엔티티 검증보다 먼저 400 으로 응답하기 위함.
     * 즐겨찾기도 같은 규칙을 쓴다.
     */
    static void validateContent(String content) {
        if (content == null || content.isBlank()) {
            throw new BusinessException(CommonErrorCode.INVALID_INPUT_VALUE, "내용을 입력해 주세요.");
        }
        if (content.codePointCount(0, content.length()) > Transaction.MAX_CONTENT_LENGTH) {
            throw new BusinessException(CommonErrorCode.INVALID_INPUT_VALUE,
                    "내용은 최대 " + Transaction.MAX_CONTENT_LENGTH + "자까지 입력할 수 있어요.");
        }
    }
}
