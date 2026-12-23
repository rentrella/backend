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
import com.example.rentrella.umbrella.entity.LockReason;
import com.example.rentrella.umbrella.entity.LossReportCategory;
import com.example.rentrella.umbrella.entity.LossReportStatus;
import com.example.rentrella.umbrella.service.LossReportService;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {
    private final AdminService service;
    private final LossReportService lossReportService;

    public record InquiryId(@NotNull @Positive Long id) {}
    public record InquiryAnswer(@NotBlank @Size(max = 2000) String content) {}
    public record SlotLock(@NotNull @Positive Long deviceId, Boolean locked,
                           LockReason reason, @Size(max = 255) String note) {}
    public record LockAll(@NotNull Boolean locked) {}
    public record UserLock(@NotNull @Positive Long userId, LocalDate endBanned) {}
    public record SlotId(@NotNull @Positive Long deviceId) {}
    public record Message(@NotNull @Positive Long userId, @NotBlank @Size(max = 1000) String text) {}
    public record BroadcastMessage(@NotBlank @Size(max = 1000) String text) {}
    public record LossReportUpdate(@NotNull LossReportStatus status, @Size(max = 1000) String note) {}
    public record OverdueReview(@NotBlank @Size(max = 1000) String note) {}

    @GetMapping("/inquiry")
    public ResponseEntity<?> getInquiries() { return ResponseEntity.ok(service.inquiries()); }

    @GetMapping("/students")
    public ResponseEntity<?> getStudents() { return ResponseEntity.ok(service.students()); }

    @PatchMapping("/inquiry/complete")
    public ResponseEntity<?> completeInquiry(@Valid @RequestBody InquiryId request) {
        service.completeInquiry(request.id());
        return ResponseEntity.ok(Map.of("status", "success"));
    }

    @PutMapping("/inquiry/{id}/answer")
    public ResponseEntity<?> answerInquiry(@PathVariable @Positive Long id,
                                           @Valid @RequestBody InquiryAnswer request) {
        return ResponseEntity.ok(service.answerInquiry(id, request.content()));
    }

    @GetMapping("/umbrella")
    public ResponseEntity<?> getUmbrellaRentalLogs() { return ResponseEntity.ok(service.rentalLogs()); }

    @GetMapping("/umbrella/events")
    public ResponseEntity<?> getUmbrellaRentalEvents() { return ResponseEntity.ok(service.rentalEvents()); }

    @GetMapping("/rentals/overdue")
    public ResponseEntity<?> overdueRentals() { return ResponseEntity.ok(service.overdueRentals()); }

    @PostMapping("/rentals/{rentalId}/remind")
    public ResponseEntity<?> remindOverdue(@PathVariable @Positive Long rentalId) {
        service.remindOverdue(rentalId);
        return ResponseEntity.accepted().build();
    }

    @PatchMapping("/rentals/{rentalId}/overdue")
    public ResponseEntity<?> reviewOverdue(@PathVariable @Positive Long rentalId,
                                           @Valid @RequestBody OverdueReview request) {
        return ResponseEntity.ok(service.reviewOverdue(rentalId, request.note()));
    }

    @GetMapping("/umbrella/loss-reports")
    public ResponseEntity<?> lossReports(@RequestParam(required = false) LossReportCategory category) {
        return ResponseEntity.ok(lossReportService.all(category));
    }

    @PatchMapping("/umbrella/loss-reports/{id}")
    public ResponseEntity<?> updateLossReport(@PathVariable @Positive Long id,
                                              @Valid @RequestBody LossReportUpdate request) {
        return ResponseEntity.ok(lossReportService.update(id, request.status(), request.note()));
    }

    @PatchMapping("/lock/umbrella")
    public ResponseEntity<?> lockUmbrella(@Valid @RequestBody SlotLock request) {
        service.lockUmbrella(request.deviceId(), request.locked() == null || request.locked(),
                request.reason(), request.note());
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

    @PatchMapping("/close")
    public ResponseEntity<?> closeUmbrellaSlot(@Valid @RequestBody SlotId request) {
        service.close(request.deviceId());
        return ResponseEntity.ok(Map.of("status", "success"));
    }

    @PatchMapping("/release")
    public ResponseEntity<?> releaseUmbrellaSlot(@Valid @RequestBody SlotId request) {
        service.release(request.deviceId());
        return ResponseEntity.ok(Map.of("status", "success"));
    }

    @PostMapping("/message")
    public ResponseEntity<?> message(@Valid @RequestBody Message request) {
        service.message(request.userId(), request.text());
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/message/all")
    public ResponseEntity<?> broadcastMessage(@Valid @RequestBody BroadcastMessage request) {
        return ResponseEntity.accepted().body(Map.of("recipientCount", service.broadcastMessage(request.text())));
    }
}
