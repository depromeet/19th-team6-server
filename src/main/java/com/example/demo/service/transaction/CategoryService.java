package com.example.demo.service.transaction;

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
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class CategoryService {

    private final TransactionCategoryRepository categoryRepository;
    private final TransactionRepository transactionRepository;
    private final FavoriteTransactionRepository favoriteTransactionRepository;
    private final MemberRepository memberRepository;

    @Transactional(readOnly = true)
    public CategoryListResponse getCategories(Long memberId) {
        List<TransactionCategory> categories = categoryRepository.findAllUsableBy(memberId);
        return new CategoryListResponse(
                filterByType(categories, TransactionType.EXPENSE),
                filterByType(categories, TransactionType.INCOME)
        );
    }

    public CategoryResponse create(Long memberId, CategoryCreateRequest request) {
        Member member = memberRepository.getReferenceById(memberId);
        int sortOrder = categoryRepository.findMaxSortOrder(memberId, request.type()) + 1;
        TransactionCategory category = TransactionCategory.createCustom(
                member, request.name().strip(), request.iconKey(), request.type(), sortOrder);
        return CategoryResponse.from(categoryRepository.save(category));
    }

    public CategoryResponse update(Long memberId, Long categoryId, CategoryUpdateRequest request) {
        TransactionCategory category = getOwnCustomCategory(memberId, categoryId);
        category.changeName(request.name().strip());
        category.changeIconKey(request.iconKey());
        return CategoryResponse.from(category);
    }

    /** 내역 · 즐겨찾기를 같은 타입의 '기타'로 옮긴 뒤 소프트 삭제한다. */
    public void delete(Long memberId, Long categoryId) {
        TransactionCategory category = getOwnCustomCategory(memberId, categoryId);
        TransactionCategory fallback = categoryRepository.findFallback(category.getType())
                .orElseThrow(() -> new IllegalStateException("'기타' 카테고리가 없습니다: " + category.getType()));

        // bulk UPDATE 가 영속성 컨텍스트를 비우므로(clearAutomatically) 삭제 표시를 먼저 해 두고 함께 flush 되게 한다
        category.delete();
        transactionRepository.moveCategory(category.getId(), fallback.getId());
        favoriteTransactionRepository.moveCategory(category.getId(), fallback.getId());
    }

    /**
     * 내역 · 즐겨찾기에 쓸 카테고리 조회. 기본 카테고리 또는 내가 만든 카테고리만 쓸 수 있다.
     */
    @Transactional(readOnly = true)
    public TransactionCategory getUsableCategory(Long memberId, Long categoryId) {
        TransactionCategory category = categoryRepository.findById(categoryId)
                .orElseThrow(() -> new BusinessException(TransactionErrorCode.CATEGORY_NOT_FOUND));
        if (!category.isUsableBy(memberId)) {
            throw new BusinessException(TransactionErrorCode.CATEGORY_ACCESS_DENIED);
        }
        return category;
    }

    private TransactionCategory getOwnCustomCategory(Long memberId, Long categoryId) {
        TransactionCategory category = getUsableCategory(memberId, categoryId);
        if (category.isDefault()) {
            throw new BusinessException(TransactionErrorCode.DEFAULT_CATEGORY_NOT_MODIFIABLE);
        }
        return category;
    }

    private List<CategoryResponse> filterByType(List<TransactionCategory> categories, TransactionType type) {
        return categories.stream()
                .filter(category -> category.getType() == type)
                .map(CategoryResponse::from)
                .toList();
    }
}
