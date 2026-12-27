package com.example.demo.service.member;

import com.example.demo.dto.member.NotificationSettingsResponse;
import com.example.demo.dto.member.NotificationSettingsUpdateRequest;
import com.example.demo.entity.member.NotificationSetting;
import com.example.demo.repository.member.NotificationSettingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 알림 설정. 행이 없으면 기본값으로 응답하고, 처음 PATCH 할 때 저장한다. */
@Service
@RequiredArgsConstructor
@Transactional
public class NotificationSettingService {

    private final NotificationSettingRepository notificationSettingRepository;

    @Transactional(readOnly = true)
    public NotificationSettingsResponse get(Long memberId) {
        return NotificationSettingsResponse.from(notificationSettingRepository.findByMemberId(memberId)
                .orElseGet(() -> NotificationSetting.createDefault(memberId)));
    }

    public NotificationSettingsResponse update(Long memberId, NotificationSettingsUpdateRequest request) {
        NotificationSetting setting = notificationSettingRepository.findByMemberId(memberId)
                .orElseGet(() -> notificationSettingRepository.save(NotificationSetting.createDefault(memberId)));
        setting.update(request.shouldIBuyResult(), request.friendShouldIBuy(), request.groupMessage(),
                request.commentOnMyPost(), request.receivedLike(), request.recordReminder(), request.monthlyRecap());
        return NotificationSettingsResponse.from(setting);
    }
}
