package com.example.rentrella.alarm;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    boolean existsByEventKey(String eventKey);
    List<Notification> findByUserIdAndDeletedFalseOrderByCreatedAtDesc(Long userId);
    Optional<Notification> findByIdAndUserIdAndDeletedFalse(Long id, Long userId);
    List<Notification> findByUserIdAndReadFalseAndDeletedFalse(Long userId);
    List<Notification> findByUserIdAndReadTrueAndDeletedFalse(Long userId);
}
