package com.example.demo.group.entity;

import com.example.demo.global.entity.BaseCreatedTimeEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 그룹. group 은 SQL 예약어라 테이블명은 group_room.
 */
@Getter
@Entity
@Table(name = "group_room")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class GroupRoom extends BaseCreatedTimeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 우리의 절약방 */
    @Column(nullable = false, length = 30)
    private String name;

    /** 썸네일 */
    @Column(name = "image_url", length = 500)
    private String imageUrl;

    private GroupRoom(String name, String imageUrl) {
        this.name = name;
        this.imageUrl = imageUrl;
    }

    public static GroupRoom create(String name, String imageUrl) {
        return new GroupRoom(name, imageUrl);
    }

    public void update(String name, String imageUrl) {
        this.name = name;
        this.imageUrl = imageUrl;
    }
}
