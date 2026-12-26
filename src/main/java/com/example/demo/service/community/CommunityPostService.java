package com.example.demo.service.community;

import com.example.demo.dto.community.CommunityAuthorResponse;
import com.example.demo.dto.community.CommunityPostDetailResponse;
import com.example.demo.dto.community.CommunityPostRequest;
import com.example.demo.entity.community.CommunityBookmark;
import com.example.demo.entity.community.CommunityPost;
import com.example.demo.entity.member.Member;
import com.example.demo.exception.community.CommunityErrorCode;
import com.example.demo.exception.member.MemberErrorCode;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.global.exception.CommonErrorCode;
import com.example.demo.repository.community.CommunityBookmarkRepository;
import com.example.demo.repository.community.CommunityPostRepository;
import com.example.demo.repository.member.MemberRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 커뮤니티 글 작성 · 조회 · 수정 · 삭제 · 북마크.
 * <ul>
 *     <li>작성은 커뮤니티 닉네임을 설정한 회원만 (없으면 409 P003, 앱이 닉네임 설정 화면으로 보낸다).</li>
 *     <li>수정 · 삭제는 작성자만 (403 P002). 삭제는 soft delete 이고, 삭제된 글은 404 다.</li>
 *     <li>북마크 추가 · 해제는 멱등이다.</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
@Transactional
public class CommunityPostService {

    private final CommunityPostRepository postRepository;
    private final CommunityBookmarkRepository bookmarkRepository;
    private final MemberRepository memberRepository;
    private final CommunityAssembler assembler;
    private final Clock clock;

    public CommunityPostDetailResponse create(Long memberId, CommunityPostRequest request) {
        Member author = memberRepository.findById(memberId)
                .orElseThrow(() -> new BusinessException(MemberErrorCode.MEMBER_NOT_FOUND));
        if (!author.hasCommunityNickname()) {
            throw new BusinessException(CommunityErrorCode.COMMUNITY_NICKNAME_REQUIRED);
        }
        CommunityPost post = postRepository.save(guard(() -> CommunityPost.create(author, request.topic(),
                request.title(), request.content(), request.imageUrlsOrEmpty())));
        return toDetail(post, memberId);
    }

    @Transactional(readOnly = true)
    public CommunityPostDetailResponse getDetail(Long postId, Long memberId) {
        return toDetail(getPost(postId), memberId);
    }

    /** 수정 후의 전체 값으로 바꾼다 (사진은 통째로 교체). */
    public CommunityPostDetailResponse update(Long postId, Long memberId, CommunityPostRequest request) {
        CommunityPost post = getPostOfAuthor(postId, memberId);
        guard(() -> {
            post.update(request.topic(), request.title(), request.content(), request.imageUrlsOrEmpty());
            return null;
        });
        return toDetail(post, memberId);
    }

    public void delete(Long postId, Long memberId) {
        getPostOfAuthor(postId, memberId).delete(LocalDateTime.now(clock));
    }

    /**
     * 북마크 (멱등). 이미 했으면 그대로다. 동시에 두 번 와도 (member_id, post_id) 유니크 제약으로 하나만 남고,
     * 충돌한 쪽도 성공으로 본다. INSERT 실패가 바깥 트랜잭션을 롤백 전용으로 만들지 않도록 트랜잭션 없이
     * 리포지토리 호출마다 따로 커밋한다.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void bookmark(Long postId, Long memberId) {
        CommunityPost post = postRepository.findById(postId)
                .orElseThrow(() -> new BusinessException(CommunityErrorCode.POST_NOT_FOUND));
        if (bookmarkRepository.existsByMemberIdAndPostId(memberId, postId)) {
            return;
        }
        try {
            bookmarkRepository.saveAndFlush(CommunityBookmark.create(memberRepository.getReferenceById(memberId), post));
        } catch (DataIntegrityViolationException e) {
            // 동시 요청이 먼저 북마크했다
        }
    }

    /** 북마크 해제 (멱등). 안 했거나 글이 삭제됐어도 성공이다. */
    public void unbookmark(Long postId, Long memberId) {
        bookmarkRepository.deleteByMemberIdAndPostId(memberId, postId);
    }

    private CommunityPostDetailResponse toDetail(CommunityPost post, Long memberId) {
        return new CommunityPostDetailResponse(
                post.getId(),
                CommunityAuthorResponse.from(post.getAuthor()),
                post.isAuthor(memberId),
                post.getTopic(),
                post.getTitle(),
                post.getContent(),
                post.imageUrls(),
                assembler.commentCount(post.getId()),
                bookmarkRepository.existsByMemberIdAndPostId(memberId, post.getId()),
                post.getCreatedAt());
    }

    private CommunityPost getPost(Long postId) {
        return postRepository.findWithAuthorById(postId)
                .orElseThrow(() -> new BusinessException(CommunityErrorCode.POST_NOT_FOUND));
    }

    private CommunityPost getPostOfAuthor(Long postId, Long memberId) {
        CommunityPost post = getPost(postId);
        if (!post.isAuthor(memberId)) {
            throw new BusinessException(CommunityErrorCode.NOT_POST_AUTHOR);
        }
        return post;
    }

    /** 엔티티 검증 예외가 500 으로 나가지 않도록 400(C001)으로 바꾼다. */
    private static <T> T guard(Supplier<T> action) {
        try {
            return action.get();
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new BusinessException(CommonErrorCode.INVALID_INPUT_VALUE, e.getMessage());
        }
    }
}
