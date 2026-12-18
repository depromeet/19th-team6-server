package com.example.demo.service.transaction;

import static com.example.demo.service.transaction.LedgerFixtures.customCategory;
import static com.example.demo.service.transaction.LedgerFixtures.defaultCategory;
import static com.example.demo.service.transaction.LedgerFixtures.fallback;
import static com.example.demo.service.transaction.LedgerFixtures.member;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.example.demo.dto.transaction.CategoryCreateRequest;
import com.example.demo.dto.transaction.CategoryListResponse;
import com.example.demo.dto.transaction.CategoryResponse;
import com.example.demo.dto.transaction.CategoryUpdateRequest;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.transaction.TransactionCategory;
import com.example.demo.entity.transaction.TransactionType;
import com.example.demo.exception.transaction.TransactionErrorCode;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.repository.transaction.FavoriteTransactionRepository;
import com.example.demo.repository.transaction.TransactionCategoryRepository;
import com.example.demo.repository.transaction.TransactionRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CategoryServiceTest {

    private static final long MEMBER_ID = 1L;
    private static final long OTHER_MEMBER_ID = 2L;

    @Mock
    private TransactionCategoryRepository categoryRepository;
    @Mock
    private TransactionRepository transactionRepository;
    @Mock
    private FavoriteTransactionRepository favoriteTransactionRepository;
    @Mock
    private MemberRepository memberRepository;

    @InjectMocks
    private CategoryService categoryService;

    private final Member me = member(MEMBER_ID);
    private final Member other = member(OTHER_MEMBER_ID);

    @Test
    void 목록은_지출과_수입으로_나눠_조회_순서를_유지한다() {
        given(categoryRepository.findAllUsableBy(MEMBER_ID)).willReturn(List.of(
                defaultCategory(1L, "식비", TransactionType.EXPENSE),
                customCategory(20L, me, "데이트", TransactionType.EXPENSE),
                fallback(8L, TransactionType.EXPENSE),
                defaultCategory(9L, "월급", TransactionType.INCOME),
                fallback(13L, TransactionType.INCOME)
        ));

        CategoryListResponse response = categoryService.getCategories(MEMBER_ID);

        assertThat(response.expense()).extracting(CategoryResponse::name).containsExactly("식비", "데이트", "기타");
        assertThat(response.expense()).extracting(CategoryResponse::isDefault).containsExactly(true, false, true);
        assertThat(response.expense()).extracting(CategoryResponse::isFallback).containsExactly(false, false, true);
        assertThat(response.income()).extracting(CategoryResponse::name).containsExactly("월급", "기타");
    }

    @Test
    void 추가하면_같은_타입_마지막_순서로_내_카테고리가_된다() {
        given(memberRepository.getReferenceById(MEMBER_ID)).willReturn(me);
        given(categoryRepository.findMaxSortOrder(MEMBER_ID, TransactionType.EXPENSE)).willReturn(7);
        given(categoryRepository.save(any(TransactionCategory.class))).willAnswer(invocation -> invocation.getArgument(0));

        categoryService.create(MEMBER_ID, new CategoryCreateRequest(TransactionType.EXPENSE, "  데이트 ", "heart"));

        ArgumentCaptor<TransactionCategory> captor = ArgumentCaptor.forClass(TransactionCategory.class);
        verify(categoryRepository).save(captor.capture());
        TransactionCategory saved = captor.getValue();
        assertThat(saved.getName()).isEqualTo("데이트");
        assertThat(saved.getIconKey()).isEqualTo("heart");
        assertThat(saved.getSortOrder()).isEqualTo(8);
        assertThat(saved.isUsableBy(MEMBER_ID)).isTrue();
        assertThat(saved.isDefault()).isFalse();
    }

    @Test
    void 내_카테고리는_이름과_아이콘을_수정할_수_있다() {
        TransactionCategory mine = customCategory(20L, me, "데이트", TransactionType.EXPENSE);
        given(categoryRepository.findById(20L)).willReturn(Optional.of(mine));

        CategoryResponse response = categoryService.update(MEMBER_ID, 20L, new CategoryUpdateRequest("연애", "love"));

        assertThat(response.name()).isEqualTo("연애");
        assertThat(mine.getIconKey()).isEqualTo("love");
    }

    @Test
    void 기본_카테고리는_수정할_수_없다() {
        given(categoryRepository.findById(1L))
                .willReturn(Optional.of(defaultCategory(1L, "식비", TransactionType.EXPENSE)));

        assertError(() -> categoryService.update(MEMBER_ID, 1L, new CategoryUpdateRequest("밥", null)),
                TransactionErrorCode.DEFAULT_CATEGORY_NOT_MODIFIABLE);
    }

    @Test
    void 다른_회원의_카테고리를_수정하면_403() {
        given(categoryRepository.findById(30L))
                .willReturn(Optional.of(customCategory(30L, other, "남의것", TransactionType.EXPENSE)));

        assertError(() -> categoryService.update(MEMBER_ID, 30L, new CategoryUpdateRequest("내꺼", null)),
                TransactionErrorCode.CATEGORY_ACCESS_DENIED);
    }

    @Test
    void 없는_카테고리면_404() {
        given(categoryRepository.findById(999L)).willReturn(Optional.empty());

        assertError(() -> categoryService.delete(MEMBER_ID, 999L), TransactionErrorCode.CATEGORY_NOT_FOUND);
    }

    @Test
    void 삭제하면_삭제_표시_후_내역과_즐겨찾기를_같은_타입의_기타로_옮긴다() {
        TransactionCategory mine = customCategory(20L, me, "데이트", TransactionType.EXPENSE);
        TransactionCategory expenseFallback = fallback(8L, TransactionType.EXPENSE);
        given(categoryRepository.findById(20L)).willReturn(Optional.of(mine));
        given(categoryRepository.findFallback(TransactionType.EXPENSE)).willReturn(Optional.of(expenseFallback));

        categoryService.delete(MEMBER_ID, 20L);

        assertThat(mine.getDeletedAt()).isNotNull();
        InOrder order = inOrder(transactionRepository, favoriteTransactionRepository);
        order.verify(transactionRepository).moveCategory(20L, 8L);
        order.verify(favoriteTransactionRepository).moveCategory(20L, 8L);
    }

    @Test
    void 기본_카테고리는_삭제할_수_없고_내역도_옮기지_않는다() {
        given(categoryRepository.findById(8L)).willReturn(Optional.of(fallback(8L, TransactionType.EXPENSE)));

        assertError(() -> categoryService.delete(MEMBER_ID, 8L), TransactionErrorCode.DEFAULT_CATEGORY_NOT_MODIFIABLE);
        verify(transactionRepository, never()).moveCategory(anyLong(), anyLong());
    }

    @Test
    void 다른_회원의_카테고리를_삭제하면_403() {
        given(categoryRepository.findById(30L))
                .willReturn(Optional.of(customCategory(30L, other, "남의것", TransactionType.EXPENSE)));

        assertError(() -> categoryService.delete(MEMBER_ID, 30L), TransactionErrorCode.CATEGORY_ACCESS_DENIED);
        verify(transactionRepository, never()).moveCategory(anyLong(), anyLong());
    }

    private void assertError(Runnable action, TransactionErrorCode errorCode) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(errorCode);
    }
}
