package com.example.demo.service.terms;

import com.example.demo.dto.terms.TermsArticleResponse;
import com.example.demo.dto.terms.TermsResponse;
import com.example.demo.dto.terms.TermsType;
import com.example.demo.exception.terms.TermsErrorCode;
import com.example.demo.global.exception.BusinessException;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.LocalDate;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

/**
 * 이용약관 · 개인정보처리방침 조회. 내용은 DB 가 아니라 src/main/resources/terms/*.json 에 있고,
 * 앱 시작 시 한 번 읽어 메모리에 둔다. 문구를 바꿀 때는 JSON 만 고쳐 배포하면 된다.
 * 파일이 없거나 형식이 틀리면 앱이 뜨지 않게 해 배포 전에 알 수 있도록 한다.
 */
@Service
public class TermsService {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final Map<TermsType, TermsResponse> cache;

    public TermsService() {
        Map<TermsType, TermsResponse> loaded = new EnumMap<>(TermsType.class);
        for (TermsType type : TermsType.values()) {
            loaded.put(type, load(type));
        }
        this.cache = Collections.unmodifiableMap(loaded);
    }

    public TermsResponse getTerms(String type) {
        return TermsType.find(type)
                .map(cache::get)
                .orElseThrow(() -> new BusinessException(TermsErrorCode.TERMS_NOT_FOUND));
    }

    private static TermsResponse load(TermsType type) {
        ClassPathResource resource = new ClassPathResource(type.resourcePath());
        try (InputStream in = resource.getInputStream()) {
            TermsDocument doc = JSON.readValue(in, TermsDocument.class);
            if (doc.title() == null || doc.effectiveDate() == null || doc.articles() == null) {
                throw new IllegalStateException(type.resourcePath() + " 에 title · effectiveDate · articles 가 모두 있어야 합니다.");
            }
            return new TermsResponse(type, doc.title(), LocalDate.parse(doc.effectiveDate()), doc.articles());
        } catch (IOException e) {
            throw new UncheckedIOException(type.resourcePath() + " 를 읽지 못했습니다.", e);
        }
    }

    /** JSON 파일 형식. effectiveDate 는 yyyy-MM-dd 문자열. */
    record TermsDocument(String title, String effectiveDate, List<TermsArticleResponse> articles) {
    }
}
