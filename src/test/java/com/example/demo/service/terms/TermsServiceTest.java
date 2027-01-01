package com.example.demo.service.terms;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.demo.dto.terms.TermsResponse;
import com.example.demo.dto.terms.TermsType;
import com.example.demo.exception.terms.TermsErrorCode;
import com.example.demo.global.exception.BusinessException;
import org.junit.jupiter.api.Test;

class TermsServiceTest {

    private final TermsService termsService = new TermsService();

    @Test
    void 서비스_이용약관을_JSON_에서_읽는다() {
        TermsResponse terms = termsService.getTerms("SERVICE");

        assertThat(terms.type()).isEqualTo(TermsType.SERVICE);
        assertThat(terms.title()).isEqualTo("서비스 이용약관");
        assertThat(terms.effectiveDate()).isNotNull();
        assertThat(terms.articles()).isNotEmpty()
                .allSatisfy(article -> {
                    assertThat(article.title()).isNotBlank();
                    assertThat(article.content()).isNotBlank();
                });
    }

    @Test
    void 개인정보처리방침을_JSON_에서_읽는다() {
        TermsResponse terms = termsService.getTerms("PRIVACY");

        assertThat(terms.type()).isEqualTo(TermsType.PRIVACY);
        assertThat(terms.title()).isEqualTo("개인정보처리방침");
        assertThat(terms.articles()).isNotEmpty();
    }

    @Test
    void 소문자_type_도_조회된다() {
        assertThat(termsService.getTerms("privacy").type()).isEqualTo(TermsType.PRIVACY);
    }

    @Test
    void 없는_type_은_TM001() {
        assertThatThrownBy(() -> termsService.getTerms("MARKETING"))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode").isEqualTo(TermsErrorCode.TERMS_NOT_FOUND);
    }
}
