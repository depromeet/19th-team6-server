package com.example.demo.repository.member;

import com.example.demo.entity.member.TermsAgreement;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TermsAgreementRepository extends JpaRepository<TermsAgreement, Long> {

    Optional<TermsAgreement> findByMemberId(Long memberId);
}
