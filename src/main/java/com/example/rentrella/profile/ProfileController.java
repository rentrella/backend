package com.example.rentrella.profile;

import com.example.rentrella.auth.domain.User;
import com.example.rentrella.auth.repository.UserRepository;
import com.example.rentrella.auth.security.AuthenticatedUser;
import com.example.rentrella.umbrella.repository.RentalRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

@RestController
@RequiredArgsConstructor
public class ProfileController {
    private final UserRepository users;
    private final RentalRepository rentals;

    @GetMapping("/profile")
    @Transactional(readOnly = true)
    public ResponseEntity<ProfileResponse> getProfile(@AuthenticationPrincipal AuthenticatedUser principal) {
        User user = users.findById(principal.id()).orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다."));
        return ResponseEntity.ok(new ProfileResponse(
                user.getName(),
                user.getEmail(),
                rentals.countByUserId(user.getId()),
                user.isHasBorrowedUmbrella(),
                user.isNotificationEnabled(),
                user.getGrade(),
                user.getClassNumber(),
                user.getNumber(),
                user.getRegisteredAt()
        ));
    }

    @PatchMapping("/profile/notifications")
    @Transactional
    public ResponseEntity<?> updateNotifications(@AuthenticationPrincipal AuthenticatedUser principal,
                                                  @Valid @RequestBody NotificationSettingRequest request) {
        User user = users.findById(principal.id()).orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다."));
        user.setNotificationsEnabled(request.enabled());
        return ResponseEntity.ok(Map.of("notificationsEnabled", user.isNotificationEnabled()));
    }
}
