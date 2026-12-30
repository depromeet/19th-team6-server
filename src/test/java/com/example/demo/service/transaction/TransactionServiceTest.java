package com.example.demo.service.transaction;

import static com.example.demo.service.transaction.LedgerFixtures.customCategory;
import static com.example.demo.service.transaction.LedgerFixtures.defaultCategory;
import static com.example.demo.service.transaction.LedgerFixtures.member;
import static com.example.demo.service.transaction.LedgerFixtures.transaction;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.example.demo.dto.transaction.MonthlyTransactionsResponse;
import com.example.demo.dto.transaction.TransactionRequest;
import com.example.demo.dto.transaction.TransactionResponse;
import com.example.demo.dto.transaction.TransactionUpdateRequest;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.transaction.Transaction;
import com.example.demo.entity.transaction.TransactionCategory;
import com.example.demo.entity.transaction.TransactionType;
import com.example.demo.exception.transaction.TransactionErrorCode;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.exception.CommonErrorCode;
import com.example.demo.global.exception.ErrorCode;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.repository.transaction.MonthlySummaryRepository;
import com.example.demo.repository.transaction.TransactionRepository;
import com.example.demo.repository.transaction.TransactionShareRepository;
import com.example.demo.service.group.ChatMessageService;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class TransactionServiceTest {

    private static final long MEMBER_ID = 1L;
    private static final LocalDate DEC_18 = LocalDate.of(2026, 12, 18);

    @Mock
    private TransactionRepository transactionRepository;
    @Mock
    private MonthlySummaryRepository monthlySummaryRepository;
    @Mock
    private MemberRepository memberRepository;
    @Mock
    private CategoryService categoryService;
    @Mock
    private SummaryService summaryService;
    @Mock
    private TransactionShareRepository transactionShareRepository;
    @Mock
    private ChatMessageService chatMessageService;

    @InjectMocks
    private TransactionService transactionService;

    private final Member me = member(MEMBER_ID);
    private final Member other = member(2L);
    private final TransactionCategory food = defaultCategory(1L, "식비", TransactionType.EXPENSE);
    private final TransactionCategory salary = defaultCategory(9L, "월급", TransactionType.INCOME);

    @BeforeEach
    void setUp() {
        given(memberRepository.getReferenceById(MEMBER_ID)).willReturn(me);
        given(categoryService.getUsableCategory(MEMBER_ID, 1L)).willReturn(food);
        given(categoryService.getUsableCategory(MEMBER_ID, 9L)).willReturn(salary);
        given(transactionRepository.save(any(Transaction.class))).willAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void 등록하면_저장하고_그날_합계에_더한다() {
        TransactionResponse response = transactionService.create(MEMBER_ID, request(TransactionType.EXPENSE, 1L, 5500, DEC_18));

        assertThat(response.type()).isEqualTo(TransactionType.EXPENSE);
        assertThat(response.categoryName()).isEqualTo("식비");
        assertThat(response.amount()).isEqualTo(5500);
        verify(summaryService).add(MEMBER_ID, DEC_18, TransactionType.EXPENSE, 5500);
    }

    @Test
    void 여러_건_등록은_건마다_저장하고_합계에_더한다() {
        List<TransactionResponse> responses = transactionService.createAll(MEMBER_ID, List.of(
                request(TransactionType.EXPENSE, 1L, 3000, DEC_18),
                request(TransactionType.INCOME, 9L, 100000, DEC_18)));

        assertThat(responses).hasSize(2);
        verify(summaryService).add(MEMBER_ID, DEC_18, TransactionType.EXPENSE, 3000);
        verify(summaryService).add(MEMBER_ID, DEC_18, TransactionType.INCOME, 100000);
    }

    @Test
    void 요청_타입과_카테고리_타입이_다르면_T006() {
        assertError(() -> transactionService.create(MEMBER_ID, request(TransactionType.INCOME, 1L, 1000, DEC_18)),
                TransactionErrorCode.CATEGORY_TYPE_MISMATCH);
        verify(transactionRepository, never()).save(any());
        verifyNoInteractions(summaryService);
    }

    @Test
    void 다른_회원의_카테고리로_등록하면_403() {
        given(categoryService.getUsableCategory(MEMBER_ID, 30L))
                .willThrow(new BusinessException(TransactionErrorCode.CATEGORY_ACCESS_DENIED));

        assertError(() -> transactionService.create(MEMBER_ID, request(TransactionType.EXPENSE, 30L, 1000, DEC_18)),
                TransactionErrorCode.CATEGORY_ACCESS_DENIED);
        verifyNoInteractions(summaryService);
    }

    @Test
    void 내용은_이모지를_1자로_세어_20자까지_허용한다() {
        String twentyWithEmoji = "가".repeat(19) + "😀";
        transactionService.create(MEMBER_ID, new TransactionRequest(TransactionType.EXPENSE, 1L, twentyWithEmoji, 1000, DEC_18));

        assertError(() -> transactionService.create(MEMBER_ID,
                        new TransactionRequest(TransactionType.EXPENSE, 1L, twentyWithEmoji + "a", 1000, DEC_18)),
                CommonErrorCode.INVALID_INPUT_VALUE);
    }

    @Test
    void 같은_날짜_같은_타입으로_수정하면_차액만_반영한다() {
        Transaction saved = transaction(100L, me, food, 5000, DEC_18);
        given(transactionRepository.findById(100L)).willReturn(Optional.of(saved));

        transactionService.update(MEMBER_ID, 100L, updateRequest(TransactionType.EXPENSE, 1L, 7000, DEC_18));

        verify(summaryService).add(MEMBER_ID, DEC_18, TransactionType.EXPENSE, 2000);
        verify(summaryService, times(1)).add(any(), any(), any(), anyLong());
    }

    @Test
    void 다른_달로_옮기면_이전_날짜에서_빼고_새_날짜에_더한다() {
        Transaction saved = transaction(100L, me, food, 5000, DEC_18);
        given(transactionRepository.findById(100L)).willReturn(Optional.of(saved));
        LocalDate jan2 = LocalDate.of(2027, 1, 2);

        transactionService.update(MEMBER_ID, 100L, updateRequest(TransactionType.EXPENSE, 1L, 5000, jan2));

        verify(summaryService).add(MEMBER_ID, DEC_18, TransactionType.EXPENSE, -5000);
        verify(summaryService).add(MEMBER_ID, jan2, TransactionType.EXPENSE, 5000);
        assertThat(saved.getDate()).isEqualTo(jan2);
    }

    @Test
    void 지출을_수입으로_바꾸면_지출에서_빼고_수입에_더한다() {
        Transaction saved = transaction(100L, me, food, 5000, DEC_18);
        given(transactionRepository.findById(100L)).willReturn(Optional.of(saved));

        transactionService.update(MEMBER_ID, 100L, updateRequest(TransactionType.INCOME, 9L, 8000, DEC_18));

        verify(summaryService).add(MEMBER_ID, DEC_18, TransactionType.EXPENSE, -5000);
        verify(summaryService).add(MEMBER_ID, DEC_18, TransactionType.INCOME, 8000);
        assertThat(saved.getType()).isEqualTo(TransactionType.INCOME);
    }

    @Test
    void 다른_회원의_내역을_수정하면_403이고_합계를_건드리지_않는다() {
        given(transactionRepository.findById(100L)).willReturn(Optional.of(transaction(100L, other, food, 5000, DEC_18)));

        assertError(() -> transactionService.update(MEMBER_ID, 100L, updateRequest(TransactionType.EXPENSE, 1L, 1, DEC_18)),
                TransactionErrorCode.TRANSACTION_ACCESS_DENIED);
        verifyNoInteractions(summaryService);
    }

    @Test
    void 없는_내역이면_404() {
        given(transactionRepository.findById(999L)).willReturn(Optional.empty());

        assertError(() -> transactionService.delete(MEMBER_ID, 999L), TransactionErrorCode.TRANSACTION_NOT_FOUND);
    }

    @Test
    void 삭제하면_soft_delete_하고_합계에서_뺀다() {
        Transaction saved = transaction(100L, me, food, 5000, DEC_18);
        given(transactionRepository.findById(100L)).willReturn(Optional.of(saved));

        transactionService.delete(MEMBER_ID, 100L);

        assertThat(saved.getDeletedAt()).isNotNull();
        verify(summaryService).add(MEMBER_ID, DEC_18, TransactionType.EXPENSE, -5000);
    }

    @Test
    void 다른_회원의_내역을_삭제하면_403() {
        Transaction others = transaction(100L, other, food, 5000, DEC_18);
        given(transactionRepository.findById(100L)).willReturn(Optional.of(others));

        assertError(() -> transactionService.delete(MEMBER_ID, 100L), TransactionErrorCode.TRANSACTION_ACCESS_DENIED);
        assertThat(others.getDeletedAt()).isNull();
        verifyNoInteractions(summaryService);
    }

    @Test
    void 월별_조회는_요약_행이_없으면_합계_0이다() {
        YearMonth december = YearMonth.of(2026, 12);
        given(transactionRepository.findAllByMemberIdAndDateBetweenOrderByDateDescIdDesc(
                MEMBER_ID, december.atDay(1), december.atEndOfMonth())).willReturn(List.of());
        given(monthlySummaryRepository.findByMemberIdAndMonth(MEMBER_ID, december.atDay(1)))
                .willReturn(Optional.empty());

        MonthlyTransactionsResponse response = transactionService.getMonthly(MEMBER_ID, december);

        assertThat(response.totalExpense()).isZero();
        assertThat(response.totalIncome()).isZero();
        assertThat(response.transactions()).isEmpty();
    }

    private TransactionRequest request(TransactionType type, long categoryId, int amount, LocalDate date) {
        return new TransactionRequest(type, categoryId, "내역", amount, date);
    }

    private TransactionUpdateRequest updateRequest(TransactionType type, long categoryId, int amount, LocalDate date) {
        return new TransactionUpdateRequest(type, categoryId, "내역", amount, date, null);
    }

    private void assertError(Runnable action, ErrorCode errorCode) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(errorCode);
    }
}
