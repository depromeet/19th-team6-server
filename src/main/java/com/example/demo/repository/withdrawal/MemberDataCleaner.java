package com.example.demo.repository.withdrawal;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Repository;

/**
 * 탈퇴한 회원의 개인 데이터와 작성한 콘텐츠를 지운다 (애플 가이드라인: 다른 사람에게 공유한 글 · 사진도 삭제).
 * 이미 soft delete 된 행(@SQLRestriction 으로 안 보이는 행)까지 지우려고 네이티브 쿼리로 FK 순서대로 지운다.
 * 호출 전에 다른 사람 글의 투표 수 캐시는 서비스가 먼저 줄여 둬야 하고, S3 에서 지울 사진 주소는 {@link #findImageUrlsOf} 로 먼저 모아야 한다.
 * <ul>
 *     <li>내 살까말까 · 커뮤니티 글: 달린 다른 사람의 댓글 · 투표 · 북마크와 함께 물리 삭제. 살까말까를 담은 채팅 카드는 FK 를 비워
 *         삭제된 카드로, 소비 공유 카드는 연결 행만 지워서 삭제된 카드(deleted=true)로 보인다.</li>
 *     <li>다른 사람 글에 단 내 댓글 · 답글: 물리 삭제. 다른 사람의 답글이 달린 내 댓글만 행을 남기고 내용 · 사진을 비워 soft delete 한다
 *         (커뮤니티는 "삭제된 댓글" 자리표시 아래 답글이 남고, 살까말까는 기존 삭제처럼 답글이 목록에서 빠진다).</li>
 *     <li>채팅: 행은 남기고(시스템 메시지 · 순서 유지) 내용 · 사진 · 결산 데이터를 비운다. 작성자는 익명화된 회원 행이라
 *         "탈퇴한 뭉치", TEXT · IMAGE · MONTHLY_RECAP 은 응답에서 deleted 로 보인다.</li>
 *     <li>내가 한 신고, 약관 동의 기록도 지운다. 의견(feedback)은 남긴다.</li>
 * </ul>
 */
@Repository
public class MemberDataCleaner {

    private static final String MY_POSTS = "select id from should_i_buy_post where author_id = :memberId";
    private static final String MY_PRODUCTS =
            "select id from should_i_buy_product where should_i_buy_post_id in (" + MY_POSTS + ")";
    private static final String COMMENTS_ON_MY_POSTS =
            "select id from should_i_buy_comment where should_i_buy_post_id in (" + MY_POSTS + ")";
    private static final String MY_TRANSACTIONS = "select id from transactions where member_id = :memberId";
    private static final String MY_COMMUNITY_POSTS = "select id from community_post where author_id = :memberId";
    private static final String MY_SHOULD_I_BUY_COMMENTS = "select id from should_i_buy_comment where member_id = :memberId";
    private static final String MY_COMMUNITY_COMMENTS = "select id from community_comment where member_id = :memberId";
    /** MySQL 은 지우는 테이블을 서브쿼리에서 바로 읽지 못해서(1093) 파생 테이블로 한 번 감싼다 */
    private static final String SHOULD_I_BUY_PARENTS_WITH_REPLIES =
            "select parent_id from (select parent_id from should_i_buy_comment where parent_id is not null) replied";
    private static final String COMMUNITY_PARENTS_WITH_REPLIES =
            "select parent_id from (select parent_id from community_comment where parent_id is not null) replied";

    /** S3 에서 지울 내가 올린 사진 주소 (살까말까 상품 · 댓글, 커뮤니티 글 · 댓글, 채팅, 프로필). 외부 주소도 섞여 있다. */
    private static final String MY_IMAGE_URLS = """
            select i.image_url from should_i_buy_product_image i
              join should_i_buy_product p on p.id = i.product_id
              join should_i_buy_post sp on sp.id = p.should_i_buy_post_id
             where sp.author_id = :memberId
            union all
            select i.image_url from should_i_buy_comment_image i
              join should_i_buy_comment c on c.id = i.comment_id
             where c.member_id = :memberId
            union all
            select i.image_url from community_post_image i
              join community_post p on p.id = i.post_id
             where p.author_id = :memberId
            union all
            select i.image_url from community_comment_image i
              join community_comment c on c.id = i.comment_id
             where c.member_id = :memberId
            union all
            select image_url from chat_message where sender_id = :memberId and image_url is not null
            union all
            select profile_image_url from member where id = :memberId and profile_image_url is not null
            """;

    /** 실행 순서가 곧 FK 순서다. */
    private static final List<String> STATEMENTS = List.of(
            // 살까말까: 내가 한 투표 (다른 사람 글의 투표 수 캐시는 서비스가 먼저 줄인다) + 내 글에 달린 투표
            "delete from should_i_buy_vote where member_id = :memberId",
            "delete from should_i_buy_vote where should_i_buy_post_id in (" + MY_POSTS + ")",
            // 내 글에 달린 댓글 (답글 → 원댓글 순서로, 사진 먼저)
            "delete from should_i_buy_comment_image where comment_id in (" + COMMENTS_ON_MY_POSTS + ")",
            "delete from should_i_buy_comment where should_i_buy_post_id in (" + MY_POSTS + ") and parent_id is not null",
            "delete from should_i_buy_comment where should_i_buy_post_id in (" + MY_POSTS + ")",
            // 채팅 카드 · 공유는 연결만 끊는다 (메시지는 남는다)
            "update chat_message set should_i_buy_post_id = null where should_i_buy_post_id in (" + MY_POSTS + ")",
            "delete from should_i_buy_share where should_i_buy_post_id in (" + MY_POSTS + ")",
            "update should_i_buy_post set purchased_product_id = null where author_id = :memberId",
            "delete from should_i_buy_product_image where product_id in (" + MY_PRODUCTS + ")",
            "delete from should_i_buy_product where should_i_buy_post_id in (" + MY_POSTS + ")",
            "delete from should_i_buy_post where author_id = :memberId",
            // 다른 사람 살까말까에 단 내 댓글: 사진 → 답글 → 답글 없는 댓글 순으로 지우고, 남의 답글이 달린 댓글은 비워서 soft delete
            "delete from should_i_buy_comment_image where comment_id in (" + MY_SHOULD_I_BUY_COMMENTS + ")",
            "delete from should_i_buy_comment where member_id = :memberId and parent_id is not null",
            "delete from should_i_buy_comment where member_id = :memberId and id not in ("
                    + SHOULD_I_BUY_PARENTS_WITH_REPLIES + ")",
            "update should_i_buy_comment set content = null, voted_type = null, voted_product_id = null,"
                    + " deleted_at = coalesce(deleted_at, :now) where member_id = :memberId",
            // 커뮤니티: 내 글 (달린 댓글 · 북마크 포함)
            "delete from community_comment_image where comment_id in"
                    + " (select id from community_comment where post_id in (" + MY_COMMUNITY_POSTS + "))",
            "delete from community_comment where post_id in (" + MY_COMMUNITY_POSTS + ") and parent_id is not null",
            "delete from community_comment where post_id in (" + MY_COMMUNITY_POSTS + ")",
            "delete from community_bookmark where post_id in (" + MY_COMMUNITY_POSTS + ")",
            "delete from community_post_image where post_id in (" + MY_COMMUNITY_POSTS + ")",
            "delete from community_post where author_id = :memberId",
            // 커뮤니티: 다른 사람 글에 단 내 댓글 (살까말까 댓글과 같은 순서)
            "delete from community_comment_image where comment_id in (" + MY_COMMUNITY_COMMENTS + ")",
            "delete from community_comment where member_id = :memberId and parent_id is not null",
            "delete from community_comment where member_id = :memberId and id not in ("
                    + COMMUNITY_PARENTS_WITH_REPLIES + ")",
            "update community_comment set content = null, deleted_at = coalesce(deleted_at, :now)"
                    + " where member_id = :memberId",
            // 채팅: 행 · 시스템 메시지는 남기고 내용 · 사진 · 결산 데이터를 비운다 (카드 미리보기 문구도 비운다)
            "update chat_message set content = null, image_url = null, recap_month = null, recap_saved_amount = null"
                    + " where sender_id = :memberId",
            // 가계부
            "delete from chat_message_transaction where transaction_id in (" + MY_TRANSACTIONS + ")",
            "delete from transaction_share where transaction_id in (" + MY_TRANSACTIONS + ")",
            "delete from transactions where member_id = :memberId",
            "delete from favorite_transaction where member_id = :memberId",
            "delete from transaction_category where member_id = :memberId",
            "delete from daily_summary where member_id = :memberId",
            "delete from monthly_summary where member_id = :memberId",
            // 그 외
            "delete from community_bookmark where member_id = :memberId",
            "delete from notification_setting where member_id = :memberId",
            "delete from report where reporter_id = :memberId",
            "delete from terms_agreement where member_id = :memberId",
            "delete from refresh_token where member_id = :memberId"
    );

    @PersistenceContext
    private EntityManager entityManager;

    /** 지우기 전에 불러야 한다. 순서 · 중복 정리 없이 주소 그대로 돌려준다. */
    @SuppressWarnings("unchecked")
    public List<String> findImageUrlsOf(Long memberId) {
        entityManager.flush();
        return entityManager.createNativeQuery(MY_IMAGE_URLS).setParameter("memberId", memberId).getResultList();
    }

    /**
     * 영속성 컨텍스트를 먼저 flush 하고, 끝나면 비운다 (지운 행이 컨텍스트에 남지 않게).
     *
     * @param now 남기는 댓글의 soft delete 시각 (Clock(Asia/Seoul) 기준)
     */
    public void deleteAllOf(Long memberId, LocalDateTime now) {
        entityManager.flush();
        for (String statement : STATEMENTS) {
            var query = entityManager.createNativeQuery(statement).setParameter("memberId", memberId);
            if (statement.contains(":now")) {
                query.setParameter("now", now);
            }
            query.executeUpdate();
        }
        entityManager.clear();
    }
}
