package com.example.demo.service.transaction;

import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.Provider;
import com.example.demo.entity.transaction.Transaction;
import com.example.demo.entity.transaction.TransactionCategory;
import com.example.demo.entity.transaction.TransactionType;
import java.time.LocalDate;
import org.springframework.test.util.ReflectionTestUtils;

/** 서비스 단위 테스트용 엔티티 (id 를 직접 넣는다) */
final class LedgerFixtures {

    private LedgerFixtures() {
    }

    static Member member(long id) {
        Member member = Member.create(Provider.KAKAO, "provider-" + id, "회원" + id, null);
        ReflectionTestUtils.setField(member, "id", id);
        return member;
    }

    static TransactionCategory defaultCategory(long id, String name, TransactionType type) {
        return withId(TransactionCategory.createDefault(name, "icon", type, 1), id);
    }

    static TransactionCategory fallback(long id, TransactionType type) {
        return withId(TransactionCategory.createFallback("etc", type, 99), id);
    }

    static TransactionCategory customCategory(long id, Member owner, String name, TransactionType type) {
        return withId(TransactionCategory.createCustom(owner, name, "icon", type, 10), id);
    }

    static Transaction transaction(long id, Member owner, TransactionCategory category, int amount, LocalDate date) {
        Transaction transaction = Transaction.create(owner, category, "내역", amount, date);
        ReflectionTestUtils.setField(transaction, "id", id);
        return transaction;
    }

    private static TransactionCategory withId(TransactionCategory category, long id) {
        ReflectionTestUtils.setField(category, "id", id);
        return category;
    }
}
