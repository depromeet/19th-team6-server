package com.example.demo.entity.shouldibuy;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Embeddable
@EqualsAndHashCode
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class ShouldIBuyShareId implements Serializable {

    @Column(name = "should_i_buy_post_id")
    private Long shouldIBuyPostId;

    @Column(name = "group_id")
    private Long groupId;
}
