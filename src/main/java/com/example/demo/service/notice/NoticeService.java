package com.example.demo.service.notice;

import com.example.demo.dto.notice.NoticeDetailResponse;
import com.example.demo.dto.notice.NoticeListResponse;
import com.example.demo.dto.notice.NoticeSummaryResponse;
import com.example.demo.entity.notice.Notice;
import com.example.demo.exception.notice.NoticeErrorCode;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.exception.CommonErrorCode;
import com.example.demo.repository.notice.NoticeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 공지사항 조회 (작성은 DB 에 직접). */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NoticeService {

    public static final int MAX_PAGE_SIZE = 50;

    private static final Sort LATEST_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

    private final NoticeRepository noticeRepository;

    public NoticeListResponse getNotices(int page, int size) {
        if (page < 0) {
            throw new BusinessException(CommonErrorCode.INVALID_INPUT_VALUE, "page 는 0 이상으로 보내 주세요.");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new BusinessException(CommonErrorCode.INVALID_INPUT_VALUE,
                    "size 는 1~" + MAX_PAGE_SIZE + " 사이로 보내 주세요.");
        }
        Page<Notice> notices = noticeRepository.findAll(PageRequest.of(page, size, LATEST_FIRST));
        return new NoticeListResponse(notices.map(NoticeSummaryResponse::from).getContent(), page, size,
                notices.getTotalElements(), notices.hasNext());
    }

    public NoticeDetailResponse getNotice(Long noticeId) {
        return noticeRepository.findById(noticeId)
                .map(NoticeDetailResponse::from)
                .orElseThrow(() -> new BusinessException(NoticeErrorCode.NOTICE_NOT_FOUND));
    }
}
