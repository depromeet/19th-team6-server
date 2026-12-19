package com.example.demo.service.shouldibuy;

import com.example.demo.entity.shouldibuy.ShouldIBuyPost;
import com.example.demo.exception.shouldibuy.ShouldIBuyErrorCode;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.repository.shouldibuy.ShouldIBuyPostRepository;
import com.example.demo.repository.shouldibuy.ShouldIBuyShareRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 살까말까 접근 검사: 작성자, 또는 글이 올라온 그룹의 현재 멤버만. 아니면 403(S002). */
@Component
@RequiredArgsConstructor
class ShouldIBuyAccessValidator {

    private final ShouldIBuyPostRepository postRepository;
    private final ShouldIBuyShareRepository shareRepository;

    /** 작성자를 fetch join 한 글. 없거나 삭제됐으면 404, 접근할 수 없으면 403. */
    ShouldIBuyPost getAccessiblePost(Long postId, Long memberId) {
        ShouldIBuyPost post = postRepository.findWithAuthorById(postId)
                .orElseThrow(() -> new BusinessException(ShouldIBuyErrorCode.SHOULD_I_BUY_NOT_FOUND));
        validateAccess(post, memberId);
        return post;
    }

    void validateAccess(ShouldIBuyPost post, Long memberId) {
        if (!post.isAuthor(memberId) && !shareRepository.existsMemberAccess(post.getId(), memberId)) {
            throw new BusinessException(ShouldIBuyErrorCode.SHOULD_I_BUY_ACCESS_DENIED);
        }
    }
}
