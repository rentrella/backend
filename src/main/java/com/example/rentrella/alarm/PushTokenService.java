package com.example.rentrella.alarm;

import com.example.rentrella.auth.repository.UserRepository;
import com.example.rentrella.auth.security.Sha256Hash;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PushTokenService {
    private final PushTokenRepository tokens;
    private final UserRepository users;

    @Transactional
    public void register(Long userId, String rawToken) {
        String token = rawToken.trim();
        var user = users.findById(userId).orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다."));
        var existing = tokens.findByTokenHash(Sha256Hash.value(token));
        if (existing.isPresent()) {
            existing.get().assignTo(user);
        } else {
            tokens.save(new PushToken(user, token));
        }
    }

    @Transactional
    public void remove(Long userId, String rawToken) {
        tokens.deleteByUserIdAndTokenHash(userId, Sha256Hash.value(rawToken.trim()));
    }
}
