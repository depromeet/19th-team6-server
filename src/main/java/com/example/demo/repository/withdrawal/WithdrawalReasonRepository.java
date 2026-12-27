package com.example.demo.repository.withdrawal;

import com.example.demo.entity.withdrawal.WithdrawalReason;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WithdrawalReasonRepository extends JpaRepository<WithdrawalReason, Long> {
}
