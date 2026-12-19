package com.example.demo.service.transaction;

import com.example.demo.entity.transaction.TransactionCategory;
import com.example.demo.entity.transaction.TransactionType;
import com.example.demo.repository.transaction.TransactionCategoryRepository;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 기본 카테고리(지출 8 / 수입 5)가 하나도 없으면 넣는다. 목록 순서 = sortOrder, 마지막은 타입별 '기타'.
 * iconKey 는 임시값으로, iOS 에셋 이름이 정해지면 맞춘다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DefaultCategoryInitializer implements ApplicationRunner {

    static final List<String[]> EXPENSE = List.of(
            new String[]{"식비", "food"},
            new String[]{"카페", "cafe"},
            new String[]{"쇼핑", "shopping"},
            new String[]{"교통", "transport"},
            new String[]{"생활", "living"},
            new String[]{"문화", "culture"},
            new String[]{"건강", "health"}
    );

    static final List<String[]> INCOME = List.of(
            new String[]{"월급", "salary"},
            new String[]{"용돈", "allowance"},
            new String[]{"부수입", "side_income"},
            new String[]{"환급", "refund"}
    );

    private static final String FALLBACK_ICON_KEY = "etc";

    private final TransactionCategoryRepository categoryRepository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (categoryRepository.existsByMemberIsNull()) {
            return;
        }
        List<TransactionCategory> categories = new ArrayList<>();
        addDefaults(categories, EXPENSE, TransactionType.EXPENSE);
        addDefaults(categories, INCOME, TransactionType.INCOME);
        categoryRepository.saveAll(categories);
        log.info("Default transaction categories initialized: {}", categories.size());
    }

    private void addDefaults(List<TransactionCategory> categories, List<String[]> defaults, TransactionType type) {
        int sortOrder = 1;
        for (String[] category : defaults) {
            categories.add(TransactionCategory.createDefault(category[0], category[1], type, sortOrder++));
        }
        categories.add(TransactionCategory.createFallback(FALLBACK_ICON_KEY, type, sortOrder));
    }
}
