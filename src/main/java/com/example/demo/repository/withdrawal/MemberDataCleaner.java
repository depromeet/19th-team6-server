package com.example.demo.repository.withdrawal;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import org.springframework.stereotype.Repository;

/**
 * 탈퇴한 회원의 개인 데이터를 물리 삭제한다. 이미 soft delete 된 행(@SQLRestriction 으로 안 보이는 행)까지 지우려고
 * 네이티브 쿼리로 FK 순서대로 지운다. 호출 전에 다른 사람 글의 투표 수 캐시는 서비스가 먼저 줄여 둬야 한다.
 * <p>
 * 남기는 것: 커뮤니티 글 · 댓글, 다른 사람 살까말까에 단 내 댓글, 채팅 메시지, 신고, 의견 (작성자는 익명화된 회원 행).
 * 내 살까말까에 달린 다른 사람의 댓글 · 투표는 글과 함께 지우고, 그 글을 담은 채팅 카드는 FK 를 비워 삭제된 카드로 보이게 한다.
 * 소비 공유 카드는 연결 행만 지워서 전부 삭제된 카드(deleted=true)로 보인다.
 */
@Repository
public class MemberDataCleaner {

    private static final String MY_POSTS = "select id from should_i_buy_post where author_id = :memberId";
    private static final String MY_PRODUCTS =
            "select id from should_i_buy_product where should_i_buy_post_id in (" + MY_POSTS + ")";
    private static final String COMMENTS_ON_MY_POSTS =
            "select id from should_i_buy_comment where should_i_buy_post_id in (" + MY_POSTS + ")";
    private static final String MY_TRANSACTIONS = "select id from transactions where member_id = :memberId";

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
            "delete from refresh_token where member_id = :memberId"
    );

    @PersistenceContext
    private EntityManager entityManager;

    /** 영속성 컨텍스트를 먼저 flush 하고, 끝나면 비운다 (지운 행이 컨텍스트에 남지 않게). */
    public void deleteAllOf(Long memberId) {
        entityManager.flush();
        for (String statement : STATEMENTS) {
            entityManager.createNativeQuery(statement).setParameter("memberId", memberId).executeUpdate();
        }
        entityManager.clear();
    }
}
