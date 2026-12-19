package com.example.demo.repository.group;

import com.example.demo.entity.group.GroupRoom;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GroupRoomRepository extends JpaRepository<GroupRoom, Long> {

    Optional<GroupRoom> findByInviteCode(String inviteCode);

    boolean existsByInviteCode(String inviteCode);
}
