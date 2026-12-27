package com.example.demo.service.member;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.demo.dto.feedback.FeedbackRequest;
import com.example.demo.dto.member.MyInfoResponse;
import com.example.demo.dto.member.NotificationSettingsResponse;
import com.example.demo.dto.member.NotificationSettingsUpdateRequest;
import com.example.demo.dto.member.ProfileUpdateRequest;
import com.example.demo.dto.notice.NoticeListResponse;
import com.example.demo.dto.notice.NoticeSummaryResponse;
import com.example.demo.entity.feedback.Feedback;
import com.example.demo.entity.feedback.FeedbackType;
import com.example.demo.entity.member.Member;
import com.example.demo.entity.member.Provider;
import com.example.demo.entity.notice.Notice;
import com.example.demo.global.config.ClockConfig;
import com.example.demo.global.config.JpaAuditingConfig;
import com.example.demo.global.exception.BusinessException;
import com.example.demo.repository.feedback.FeedbackRepository;
import com.example.demo.repository.member.MemberRepository;
import com.example.demo.repository.member.NotificationSettingRepository;
import com.example.demo.repository.notice.NoticeRepository;
import com.example.demo.service.feedback.FeedbackService;
import com.example.demo.service.notice.NoticeService;
import jakarta.persistence.EntityManager;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;

/** 실제 DB(H2)에서 마이 탭 프로필 · 알림 설정 · 공지 · 의견을 검증한다. */
@DataJpaTest
@Import({MemberService.class, NotificationSettingService.class, NoticeService.class, FeedbackService.class,
        JpaAuditingConfig.class, ClockConfig.class})
class MyPageServiceJpaTest {

    @Autowired
    private MemberService memberService;
    @Autowired
    private NotificationSettingService notificationSettingService;
    @Autowired
    private NoticeService noticeService;
    @Autowired
    private FeedbackService feedbackService;
    @Autowired
    private MemberRepository memberRepository;
    @Autowired
    private NotificationSettingRepository notificationSettingRepository;
    @Autowired
    private NoticeRepository noticeRepository;
    @Autowired
    private FeedbackRepository feedbackRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private EntityManager em;

    @Test
    void 규칙에_안_맞는_기존_닉네임은_수정하기_전까지_그대로다() {
        Member kakao = save(Provider.KAKAO, "카카오 닉네임 :)", "https://k.kakaocdn.net/profile.jpg");
        Member apple = save(Provider.APPLE, "사용자1234", null);

        MyInfoResponse kakaoInfo = memberService.getMyInfo(kakao.getId());
        assertThat(kakaoInfo.nickname()).isEqualTo("카카오 닉네임 :)");
        assertThat(kakaoInfo.profileImageUrl()).isEqualTo("https://k.kakaocdn.net/profile.jpg");
        assertThat(kakaoInfo.communityNickname()).isNull();
        assertThat(kakaoInfo.provider()).isEqualTo(Provider.KAKAO);

        // 다른 마이 탭 설정을 바꿔도 닉네임은 그대로
        notificationSettingService.update(apple.getId(), updateRequest(null, false));
        memberService.logout(apple.getId());
        flushAndClear();
        assertThat(memberService.getMyInfo(apple.getId()).nickname()).isEqualTo("사용자1234");
    }

    @Test
    void 프로필을_수정하고_사진이_null_이면_기본_이미지로_돌린다() {
        Member member = save(Provider.KAKAO, "카카오 닉네임 :)", "https://k.kakaocdn.net/profile.jpg");

        MyInfoResponse updated = memberService.updateProfile(member.getId(),
                new ProfileUpdateRequest("뭉치", null));
        flushAndClear();

        assertThat(updated.nickname()).isEqualTo("뭉치");
        Member reloaded = memberRepository.findById(member.getId()).orElseThrow();
        assertThat(reloaded.getNickname()).isEqualTo("뭉치");
        assertThat(reloaded.getProfileImageUrl()).isNull();
    }

    @Test
    void 없는_회원이면_404() {
        assertThatThrownBy(() -> memberService.getMyInfo(-1L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode.code").isEqualTo("M001");
    }

    @Test
    void 알림_설정_행이_없으면_기본값으로_응답하고_저장하지_않는다() {
        Member member = save(Provider.KAKAO, "뭉치", null);

        NotificationSettingsResponse settings = notificationSettingService.get(member.getId());

        assertThat(settings).isEqualTo(new NotificationSettingsResponse(true, true, true, false, true, false, true));
        assertThat(notificationSettingRepository.findByMemberId(member.getId())).isEmpty();
    }

    @Test
    void 알림_설정은_보낸_항목만_바꾸고_저장한다() {
        Member member = save(Provider.KAKAO, "뭉치", null);

        notificationSettingService.update(member.getId(), updateRequest(true, null));
        flushAndClear();
        notificationSettingService.update(member.getId(), updateRequest(null, false));
        flushAndClear();

        assertThat(notificationSettingService.get(member.getId()))
                .isEqualTo(new NotificationSettingsResponse(true, true, false, false, true, true, true));
        assertThat(notificationSettingRepository.count()).isEqualTo(1);
    }

    @Test
    void 공지는_최신순으로_페이지를_나눈다() {
        Notice oldest = noticeRepository.save(Notice.create("첫 공지", "본문1"));
        Notice middle = noticeRepository.save(Notice.create("두번째 공지", "본문2"));
        Notice latest = noticeRepository.save(Notice.create("세번째 공지", "본문3"));
        setCreatedAt(oldest, LocalDateTime.of(2026, 12, 1, 9, 0));
        setCreatedAt(middle, LocalDateTime.of(2026, 12, 10, 9, 0));
        setCreatedAt(latest, LocalDateTime.of(2026, 12, 20, 9, 0));

        NoticeListResponse first = noticeService.getNotices(0, 2);
        NoticeListResponse second = noticeService.getNotices(1, 2);
        NoticeListResponse beyond = noticeService.getNotices(2, 2);

        assertThat(first.items()).extracting(NoticeSummaryResponse::title).containsExactly("세번째 공지", "두번째 공지");
        assertThat(first.hasNext()).isTrue();
        assertThat(first.totalCount()).isEqualTo(3);
        assertThat(second.items()).extracting(NoticeSummaryResponse::title).containsExactly("첫 공지");
        assertThat(second.hasNext()).isFalse();
        assertThat(beyond.items()).isEmpty();
        assertThat(noticeService.getNotice(middle.getId()).body()).isEqualTo("본문2");
    }

    @Test
    void 공지_page_size_범위를_벗어나면_400_없는_id_는_404() {
        assertThatThrownBy(() -> noticeService.getNotices(-1, 20))
                .extracting("errorCode.code").isEqualTo("C001");
        for (int size : List.of(0, 51)) {
            assertThatThrownBy(() -> noticeService.getNotices(0, size))
                    .extracting("errorCode.code").isEqualTo("C001");
        }
        assertThatThrownBy(() -> noticeService.getNotice(-1L))
                .isInstanceOf(BusinessException.class)
                .extracting("errorCode.code").isEqualTo("N001");
    }

    @Test
    void 의견을_저장한다() {
        Member member = save(Provider.KAKAO, "뭉치", null);

        feedbackService.send(member.getId(), new FeedbackRequest(FeedbackType.IMPROVEMENT, "다크 모드 주세요"));
        flushAndClear();

        Feedback feedback = feedbackRepository.findAll().get(0);
        assertThat(feedback.getMember().getId()).isEqualTo(member.getId());
        assertThat(feedback.getType()).isEqualTo(FeedbackType.IMPROVEMENT);
        assertThat(feedback.getContent()).isEqualTo("다크 모드 주세요");
        assertThat(feedback.getCreatedAt()).isNotNull();
    }

    private Member save(Provider provider, String nickname, String profileImageUrl) {
        return memberRepository.save(Member.create(provider, "id-" + System.nanoTime(), nickname, profileImageUrl));
    }

    /** recordReminder · groupMessage 만 보내고 나머지는 null */
    private static NotificationSettingsUpdateRequest updateRequest(Boolean recordReminder, Boolean groupMessage) {
        return new NotificationSettingsUpdateRequest(null, null, groupMessage, null, null, recordReminder, null);
    }

    private void setCreatedAt(Notice notice, LocalDateTime createdAt) {
        em.flush();
        jdbcTemplate.update("update notice set created_at = ? where id = ?", createdAt, notice.getId());
        em.clear();
    }

    private void flushAndClear() {
        em.flush();
        em.clear();
    }
}
