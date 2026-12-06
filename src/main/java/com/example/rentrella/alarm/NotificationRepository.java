package com.example.rentrella.alarm;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    boolean existsByEventKey(String eventKey);
    List<Notification> findByUserIdOrderByCreatedAtDesc(Long userId);
}
