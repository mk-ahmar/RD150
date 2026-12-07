package com.rd150.webapp.repository;

import com.rd150.webapp.model.GroupMessage;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GroupMessageRepository extends JpaRepository<GroupMessage, Long> {

    List<GroupMessage> findByGroupIdOrderByIdAsc(Long groupId);

    List<GroupMessage> findByGroupIdAndIdGreaterThanOrderByIdAsc(Long groupId, Long afterId);

    Optional<GroupMessage> findTopByGroupIdOrderByIdDesc(Long groupId);
}
