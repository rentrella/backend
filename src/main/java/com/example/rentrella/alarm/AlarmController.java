package com.example.rentrella.alarm;

import com.example.rentrella.auth.security.AuthenticatedUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class AlarmController {
    private final NotificationService notifications;

    @GetMapping("/alarm")
    public ResponseEntity<?> getAlarms(@AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok(notifications.forUser(user.id()));
    }
}
