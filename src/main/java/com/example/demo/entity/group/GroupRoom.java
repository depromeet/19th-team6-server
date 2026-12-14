package com.example.demo.entity.group;

import com.example.demo.global.entity.BaseCreatedTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 그룹. group 은 SQL 예약어라 테이블명은 group_room.
 */
@Getter
@Entity
@Table(
        name = "group_room",
        uniqueConstraints = @UniqueConstraint(name = "uk_group_invite_code", columnNames = "invite_code")
)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GroupRoom extends BaseCreatedTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 우리의 절약방 */
    @Column(nullable = false, length = 30)
    private String name;

    /** 썸네일 */
    @Column(name = "thumbnail_url", length = 500)
    private String thumbnailUrl;

    /**
     * 방 초대코드 (SAVE4821). 추측하기 어려운 값을 서비스에서 생성하고,
     * 유니크 제약 위반 시 다시 생성한다.
     */
    @Column(name = "invite_code", nullable = false, length = 20)
    private String inviteCode;

    private GroupRoom(String name, String thumbnailUrl, String inviteCode) {
        this.name = name;
        this.thumbnailUrl = thumbnailUrl;
        this.inviteCode = inviteCode;
    }

    public static GroupRoom create(String name, String thumbnailUrl, String inviteCode) {
        return new GroupRoom(name, thumbnailUrl, inviteCode);
    }

    public void update(String name, String thumbnailUrl) {
        this.name = name;
        this.thumbnailUrl = thumbnailUrl;
    }
}
