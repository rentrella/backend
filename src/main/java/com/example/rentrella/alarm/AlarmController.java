package com.example.rentrella.alarm;

import com.example.rentrella.auth.security.AuthenticatedUser;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@RestController
@RequiredArgsConstructor
public class AlarmController {
    private final NotificationService notifications;
    private final PushTokenService pushTokens;

    public record PushTokenRequest(@NotBlank @Size(max = 2048) String token) {}

    @GetMapping("/alarm")
    public ResponseEntity<?> getAlarms(@AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok(notifications.forUser(user.id()));
    }

    @PatchMapping("/alarm/{id}/read")
    public ResponseEntity<Void> markRead(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable Long id) {
        notifications.markRead(user.id(), id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/alarm/read")
    public ResponseEntity<Void> markAllRead(@AuthenticationPrincipal AuthenticatedUser user) {
        notifications.markAllRead(user.id());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/alarm/read")
    public ResponseEntity<Void> deleteRead(@AuthenticationPrincipal AuthenticatedUser user) {
        notifications.deleteRead(user.id());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/alarm/push-tokens")
    public ResponseEntity<?> registerPushToken(@AuthenticationPrincipal AuthenticatedUser user,
                                               @Valid @RequestBody PushTokenRequest request) {
        pushTokens.register(user.id(), request.token());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/alarm/push-tokens")
    public ResponseEntity<?> removePushToken(@AuthenticationPrincipal AuthenticatedUser user,
                                             @Valid @RequestBody PushTokenRequest request) {
        pushTokens.remove(user.id(), request.token());
        return ResponseEntity.noContent().build();
    }
}
