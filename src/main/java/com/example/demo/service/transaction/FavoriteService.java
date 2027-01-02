package com.example.demo.service.transaction;

import com.example.demo.dto.transaction.FavoriteCreateRequest;
import com.example.demo.dto.transaction.FavoriteListResponse;
import com.example.demo.dto.transaction.FavoriteResponse;
import com.example.demo.dto.transaction.TransactionResponse;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.transaction.FavoriteTransaction;
import com.example.demo.entity.transaction.Transaction;
import com.example.demo.entity.transaction.TransactionCategory;
import com.example.demo.exception.transaction.TransactionErrorCode;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.exception.CommonErrorCode;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.repository.transaction.FavoriteTransactionRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class FavoriteService {

    private final FavoriteTransactionRepository favoriteRepository;
    private final MemberRepository memberRepository;
    private final CategoryService categoryService;
    private final TransactionService transactionService;
    private final Clock clock;

    @Transactional(readOnly = true)
    public FavoriteListResponse getFavorites(Long memberId) {
        List<FavoriteResponse> favorites = favoriteRepository.findAllByMemberIdOrderBySortOrderAscIdAsc(memberId)
                .stream()
                .map(FavoriteResponse::from)
                .toList();
        return new FavoriteListResponse(favorites.size(), FavoriteTransaction.MAX_COUNT, favorites);
    }

    /** 기존 내역(transactionId)에서 또는 직접(categoryId · content · amount) 추가한다. 최대 14개. */
    public FavoriteResponse add(Long memberId, FavoriteCreateRequest request) {
        long currentCount = favoriteRepository.countByMemberId(memberId);
        if (currentCount >= FavoriteTransaction.MAX_COUNT) {
            throw new BusinessException(TransactionErrorCode.FAVORITE_LIMIT_EXCEEDED);
        }

        FavoriteFields fields = resolveFields(memberId, request);
        Member member = memberRepository.getReferenceById(memberId);
        int sortOrder = favoriteRepository.findMaxSortOrder(memberId) + 1;
        FavoriteTransaction favorite = favoriteRepository.save(
                FavoriteTransaction.create(member, fields.category(), fields.content(), fields.amount(), sortOrder,
                        currentCount));
        return FavoriteResponse.from(favorite);
    }

    /** 등록과 같은 필드 · 검증으로 전체 수정한다 (순서는 그대로). */
    public FavoriteResponse update(Long memberId, Long favoriteId, FavoriteCreateRequest request) {
        FavoriteTransaction favorite = getOwnFavorite(memberId, favoriteId);
        FavoriteFields fields = resolveFields(memberId, request);
        favorite.update(fields.category(), fields.content(), fields.amount());
        return FavoriteResponse.from(favorite);
    }

    public void delete(Long memberId, Long favoriteId) {
        favoriteRepository.delete(getOwnFavorite(memberId, favoriteId));
    }

    /** 즐겨찾기 내용 그대로 오늘(한국 시간) 날짜에 내역을 기록한다. */
    public TransactionResponse record(Long memberId, Long favoriteId) {
        FavoriteTransaction favorite = getOwnFavorite(memberId, favoriteId);
        TransactionCategory category = favorite.getCategory();
        Transaction transaction = transactionService.record(memberId, category.getType(), category.getId(),
                favorite.getContent(), favorite.getAmount(), LocalDate.now(clock));
        return TransactionResponse.from(transaction);
    }

    /** transactionId 가 있으면 그 내역의 카테고리 · 내용 · 금액, 없으면 categoryId · content · amount 로 정한다. */
    private FavoriteFields resolveFields(Long memberId, FavoriteCreateRequest request) {
        if (request.transactionId() != null) {
            Transaction transaction = transactionService.getOwnTransaction(memberId, request.transactionId());
            return new FavoriteFields(transaction.getCategory(), transaction.getContent(), transaction.getAmount());
        }
        if (request.categoryId() == null || request.amount() == null) {
            throw new BusinessException(CommonErrorCode.INVALID_INPUT_VALUE,
                    "transactionId 또는 categoryId · content · amount 를 입력해 주세요.");
        }
        TransactionService.validateContent(request.content());
        TransactionCategory category = categoryService.getUsableCategory(memberId, request.categoryId());
        return new FavoriteFields(category, request.content(), request.amount());
    }

    private record FavoriteFields(TransactionCategory category, String content, int amount) {
    }

    private FavoriteTransaction getOwnFavorite(Long memberId, Long favoriteId) {
        FavoriteTransaction favorite = favoriteRepository.findById(favoriteId)
                .orElseThrow(() -> new BusinessException(TransactionErrorCode.FAVORITE_NOT_FOUND));
        if (!favorite.isOwner(memberId)) {
            throw new BusinessException(TransactionErrorCode.FAVORITE_ACCESS_DENIED);
        }
        return favorite;
    }
}
