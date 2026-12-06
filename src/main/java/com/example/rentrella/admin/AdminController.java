package com.example.rentrella.admin;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {
    private final AdminService service;

    public record InquiryId(@NotNull @Positive Long id) {}
    public record SlotLock(@NotNull @Positive Long deviceId, Boolean locked) {}
    public record LockAll(@NotNull Boolean locked) {}
    public record UserLock(@NotNull @Positive Long userId, LocalDate endBanned) {}
    public record SlotId(@NotNull @Positive Long deviceId) {}
    public record Message(@NotNull @Positive Long userId, @NotBlank @Size(max = 1000) String text) {}

    @GetMapping("/inquiry")
    public ResponseEntity<?> getInquiries() { return ResponseEntity.ok(service.inquiries()); }

    @PatchMapping("/inquiry/complete")
    public ResponseEntity<?> completeInquiry(@Valid @RequestBody InquiryId request) {
        service.completeInquiry(request.id());
        return ResponseEntity.ok(Map.of("status", "success"));
    }

    @GetMapping("/umbrella")
    public ResponseEntity<?> getUmbrellaRentalLogs() { return ResponseEntity.ok(service.rentalLogs()); }

    @GetMapping("/umbrella/events")
    public ResponseEntity<?> getUmbrellaRentalEvents() { return ResponseEntity.ok(service.rentalEvents()); }

    @PatchMapping("/lock/umbrella")
    public ResponseEntity<?> lockUmbrella(@Valid @RequestBody SlotLock request) {
        service.lockUmbrella(request.deviceId(), request.locked() == null || request.locked());
        return ResponseEntity.ok(Map.of("status", "success"));
    }

    @PatchMapping("/lock/all")
    public ResponseEntity<?> lockAll(@Valid @RequestBody LockAll request) {
        service.lockAll(request.locked());
        return ResponseEntity.ok(Map.of("status", "success"));
    }

    @PatchMapping("/lock/user")
    public ResponseEntity<?> lockUser(@Valid @RequestBody UserLock request) {
        service.lockUser(request.userId(), request.endBanned());
        return ResponseEntity.ok(Map.of("status", "success"));
    }

    @PatchMapping("/open")
    public ResponseEntity<?> openUmbrellaSlot(@RequestBody(required = false) SlotId request,
                                              @RequestParam(required = false) Long deviceId) {
        Long selected = request == null ? deviceId : request.deviceId();
        if (selected == null || selected <= 0) throw new IllegalArgumentException("deviceId가 필요합니다.");
        service.open(selected);
        return ResponseEntity.ok(Map.of("status", "success"));
    }

    @PostMapping("/message")
    public ResponseEntity<?> message(@Valid @RequestBody Message request) {
        service.message(request.userId(), request.text());
        return ResponseEntity.accepted().build();
    }
}
