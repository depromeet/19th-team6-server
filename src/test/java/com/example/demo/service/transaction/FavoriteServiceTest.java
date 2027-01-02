package com.example.demo.service.transaction;

import static com.example.demo.service.transaction.LedgerFixtures.customCategory;
import static com.example.demo.service.transaction.LedgerFixtures.defaultCategory;
import static com.example.demo.service.transaction.LedgerFixtures.member;
import static com.example.demo.service.transaction.LedgerFixtures.transaction;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.example.demo.dto.transaction.FavoriteCreateRequest;
import com.example.demo.dto.transaction.FavoriteResponse;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.transaction.FavoriteTransaction;
import com.example.demo.entity.transaction.Transaction;
import com.example.demo.entity.transaction.TransactionCategory;
import com.example.demo.entity.transaction.TransactionType;
import com.example.demo.exception.transaction.TransactionErrorCode;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.exception.CommonErrorCode;
import com.example.demo.global.exception.ErrorCode;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.repository.transaction.FavoriteTransactionRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class FavoriteServiceTest {

    private static final long MEMBER_ID = 1L;
    // UTC 12/17 15:30 = 한국 12/18 00:30
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-17T15:30:00Z"), ZoneId.of("Asia/Seoul"));

    @Mock
    private FavoriteTransactionRepository favoriteRepository;
    @Mock
    private MemberRepository memberRepository;
    @Mock
    private CategoryService categoryService;
    @Mock
    private TransactionService transactionService;

    private FavoriteService favoriteService;
    private final Member me = member(MEMBER_ID);
    private final Member other = member(2L);
    private final TransactionCategory food = defaultCategory(1L, "식비", TransactionType.EXPENSE);

    @BeforeEach
    void setUp() {
        favoriteService = new FavoriteService(favoriteRepository, memberRepository, categoryService,
                transactionService, CLOCK);
        given(memberRepository.getReferenceById(MEMBER_ID)).willReturn(me);
        given(favoriteRepository.save(any(FavoriteTransaction.class))).willAnswer(invocation -> invocation.getArgument(0));
        given(favoriteRepository.findMaxSortOrder(MEMBER_ID)).willReturn(3);
    }

    @Test
    void 직접_추가하면_마지막_순서로_저장한다() {
        given(favoriteRepository.countByMemberId(MEMBER_ID)).willReturn(3L);
        given(categoryService.getUsableCategory(MEMBER_ID, 1L)).willReturn(food);

        FavoriteResponse response = favoriteService.add(MEMBER_ID, new FavoriteCreateRequest(null, 1L, "학식", 5500));

        assertThat(response.content()).isEqualTo("학식");
        assertThat(response.type()).isEqualTo(TransactionType.EXPENSE);
        ArgumentCaptor<FavoriteTransaction> captor = ArgumentCaptor.forClass(FavoriteTransaction.class);
        verify(favoriteRepository).save(captor.capture());
        assertThat(captor.getValue().getSortOrder()).isEqualTo(4);
    }

    @Test
    void 기존_내역에서_추가하면_그_내역의_카테고리_내용_금액을_쓴다() {
        given(favoriteRepository.countByMemberId(MEMBER_ID)).willReturn(0L);
        Transaction saved = transaction(100L, me, food, 3000, LocalDate.of(2026, 12, 1));
        given(transactionService.getOwnTransaction(MEMBER_ID, 100L)).willReturn(saved);

        FavoriteResponse response = favoriteService.add(MEMBER_ID, new FavoriteCreateRequest(100L, null, null, null));

        assertThat(response.categoryId()).isEqualTo(1L);
        assertThat(response.content()).isEqualTo("내역");
        assertThat(response.amount()).isEqualTo(3000);
    }

    @Test
    void 다른_회원의_내역으로는_추가할_수_없다() {
        given(favoriteRepository.countByMemberId(MEMBER_ID)).willReturn(0L);
        given(transactionService.getOwnTransaction(MEMBER_ID, 100L))
                .willThrow(new BusinessException(TransactionErrorCode.TRANSACTION_ACCESS_DENIED));

        assertError(() -> favoriteService.add(MEMBER_ID, new FavoriteCreateRequest(100L, null, null, null)),
                TransactionErrorCode.TRANSACTION_ACCESS_DENIED);
        verify(favoriteRepository, never()).save(any());
    }

    @Test
    void 다른_회원의_카테고리로는_추가할_수_없다() {
        given(favoriteRepository.countByMemberId(MEMBER_ID)).willReturn(0L);
        given(categoryService.getUsableCategory(MEMBER_ID, 30L))
                .willThrow(new BusinessException(TransactionErrorCode.CATEGORY_ACCESS_DENIED));

        assertError(() -> favoriteService.add(MEMBER_ID, new FavoriteCreateRequest(null, 30L, "남의것", 1000)),
                TransactionErrorCode.CATEGORY_ACCESS_DENIED);
    }

    @Test
    void 이미_14개면_추가할_수_없다() {
        given(favoriteRepository.countByMemberId(MEMBER_ID)).willReturn(14L);

        assertError(() -> favoriteService.add(MEMBER_ID, new FavoriteCreateRequest(null, 1L, "학식", 5500)),
                TransactionErrorCode.FAVORITE_LIMIT_EXCEEDED);
        verify(favoriteRepository, never()).save(any());
    }

    @Test
    void 직접_추가인데_필드가_빠지면_400() {
        given(favoriteRepository.countByMemberId(MEMBER_ID)).willReturn(0L);

        assertError(() -> favoriteService.add(MEMBER_ID, new FavoriteCreateRequest(null, 1L, "학식", null)),
                CommonErrorCode.INVALID_INPUT_VALUE);
        assertError(() -> favoriteService.add(MEMBER_ID, new FavoriteCreateRequest(null, null, "학식", 5500)),
                CommonErrorCode.INVALID_INPUT_VALUE);
        assertError(() -> favoriteService.add(MEMBER_ID, new FavoriteCreateRequest(null, 1L, " ", 5500)),
                CommonErrorCode.INVALID_INPUT_VALUE);
    }

    @Test
    void 즐겨찾기로_기록하면_한국_시간_오늘_날짜로_카테고리_타입대로_등록한다() {
        FavoriteTransaction favorite = favorite(50L, me, food);
        given(favoriteRepository.findById(50L)).willReturn(Optional.of(favorite));
        given(transactionService.record(MEMBER_ID, TransactionType.EXPENSE, 1L, "학식", 5500, LocalDate.of(2026, 12, 18)))
                .willReturn(transaction(200L, me, food, 5500, LocalDate.of(2026, 12, 18)));

        assertThat(favoriteService.record(MEMBER_ID, 50L).date()).isEqualTo(LocalDate.of(2026, 12, 18));
    }

    @Test
    void 다른_회원의_즐겨찾기로_기록하거나_삭제하면_403() {
        TransactionCategory othersCategory = customCategory(30L, other, "남의것", TransactionType.EXPENSE);
        given(favoriteRepository.findById(50L)).willReturn(Optional.of(favorite(50L, other, othersCategory)));

        assertError(() -> favoriteService.record(MEMBER_ID, 50L), TransactionErrorCode.FAVORITE_ACCESS_DENIED);
        assertError(() -> favoriteService.delete(MEMBER_ID, 50L), TransactionErrorCode.FAVORITE_ACCESS_DENIED);
        verify(favoriteRepository, never()).delete(any());
        verify(transactionService, never()).record(any(), any(), any(), any(), anyInt(), any());
    }

    @Test
    void 없는_즐겨찾기면_404() {
        given(favoriteRepository.findById(999L)).willReturn(Optional.empty());

        assertError(() -> favoriteService.delete(MEMBER_ID, 999L), TransactionErrorCode.FAVORITE_NOT_FOUND);
    }

    @Test
    void 직접_수정하면_카테고리_내용_금액을_바꾸고_순서는_그대로다() {
        FavoriteTransaction favorite = favorite(50L, me, food);
        TransactionCategory cafe = defaultCategory(2L, "카페", TransactionType.EXPENSE);
        given(favoriteRepository.findById(50L)).willReturn(Optional.of(favorite));
        given(categoryService.getUsableCategory(MEMBER_ID, 2L)).willReturn(cafe);

        FavoriteResponse response = favoriteService.update(MEMBER_ID, 50L,
                new FavoriteCreateRequest(null, 2L, "아아", 4500));

        assertThat(response).isEqualTo(
                new FavoriteResponse(50L, TransactionType.EXPENSE, 2L, "카페", "icon", true, "아아", 4500));
        assertThat(favorite.getSortOrder()).isEqualTo(1);
    }

    @Test
    void 기존_내역으로_수정하면_그_내역의_카테고리_내용_금액을_쓴다() {
        FavoriteTransaction favorite = favorite(50L, me, food);
        given(favoriteRepository.findById(50L)).willReturn(Optional.of(favorite));
        given(transactionService.getOwnTransaction(MEMBER_ID, 100L))
                .willReturn(transaction(100L, me, food, 3000, LocalDate.of(2026, 12, 1)));

        FavoriteResponse response = favoriteService.update(MEMBER_ID, 50L,
                new FavoriteCreateRequest(100L, null, null, null));

        assertThat(response.content()).isEqualTo("내역");
        assertThat(response.amount()).isEqualTo(3000);
    }

    @Test
    void 수정도_등록과_같이_검증한다() {
        FavoriteTransaction favorite = favorite(50L, me, food);
        given(favoriteRepository.findById(50L)).willReturn(Optional.of(favorite));
        given(categoryService.getUsableCategory(MEMBER_ID, 30L))
                .willThrow(new BusinessException(TransactionErrorCode.CATEGORY_ACCESS_DENIED));
        given(transactionService.getOwnTransaction(MEMBER_ID, 100L))
                .willThrow(new BusinessException(TransactionErrorCode.TRANSACTION_ACCESS_DENIED));

        assertError(() -> favoriteService.update(MEMBER_ID, 50L, new FavoriteCreateRequest(null, 1L, "학식", null)),
                CommonErrorCode.INVALID_INPUT_VALUE);
        assertError(() -> favoriteService.update(MEMBER_ID, 50L, new FavoriteCreateRequest(null, null, "학식", 5500)),
                CommonErrorCode.INVALID_INPUT_VALUE);
        assertError(() -> favoriteService.update(MEMBER_ID, 50L, new FavoriteCreateRequest(null, 1L, " ", 5500)),
                CommonErrorCode.INVALID_INPUT_VALUE);
        assertError(() -> favoriteService.update(MEMBER_ID, 50L, new FavoriteCreateRequest(null, 30L, "남의것", 1000)),
                TransactionErrorCode.CATEGORY_ACCESS_DENIED);
        assertError(() -> favoriteService.update(MEMBER_ID, 50L, new FavoriteCreateRequest(100L, null, null, null)),
                TransactionErrorCode.TRANSACTION_ACCESS_DENIED);
        assertThat(favorite.getContent()).isEqualTo("학식");
        assertThat(favorite.getAmount()).isEqualTo(5500);
    }

    @Test
    void 다른_회원의_즐겨찾기를_수정하면_403_없으면_404() {
        TransactionCategory othersCategory = customCategory(30L, other, "남의것", TransactionType.EXPENSE);
        FavoriteTransaction others = favorite(50L, other, othersCategory);
        given(favoriteRepository.findById(50L)).willReturn(Optional.of(others));
        given(favoriteRepository.findById(999L)).willReturn(Optional.empty());
        given(categoryService.getUsableCategory(MEMBER_ID, 1L)).willReturn(food);

        assertError(() -> favoriteService.update(MEMBER_ID, 50L, new FavoriteCreateRequest(null, 1L, "바꿈", 1000)),
                TransactionErrorCode.FAVORITE_ACCESS_DENIED);
        assertError(() -> favoriteService.update(MEMBER_ID, 999L, new FavoriteCreateRequest(null, 1L, "바꿈", 1000)),
                TransactionErrorCode.FAVORITE_NOT_FOUND);
        assertThat(others.getContent()).isEqualTo("학식");
    }

    private FavoriteTransaction favorite(long id, Member owner, TransactionCategory category) {
        FavoriteTransaction favorite = FavoriteTransaction.create(owner, category, "학식", 5500, 1, 0);
        ReflectionTestUtils.setField(favorite, "id", id);
        return favorite;
    }

    private void assertError(Runnable action, ErrorCode errorCode) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(errorCode);
    }
}
