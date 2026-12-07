package com.example.rentrella.alarm;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface PushTokenRepository extends JpaRepository<PushToken, Long> {
    Optional<PushToken> findByTokenHash(String tokenHash);
    List<PushToken> findByUserId(Long userId);
    void deleteByUserIdAndTokenHash(Long userId, String tokenHash);
}
