package com.example.rentrella.umbrella.controller;

import com.example.rentrella.auth.security.AuthenticatedUser;
import com.example.rentrella.umbrella.dto.RentRequest;
import com.example.rentrella.umbrella.service.UmbrellaService;
import com.example.rentrella.umbrella.service.LossReportService;
import com.example.rentrella.umbrella.dto.LossReportRequest;
import com.example.rentrella.umbrella.dto.SlotLockRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/umbrella")
@RequiredArgsConstructor
public class UmbrellaController {
    private final UmbrellaService umbrellaService;
    private final LossReportService lossReportService;

    @GetMapping
    public ResponseEntity<?> getAvailableUmbrellas() {
        return ResponseEntity.ok(umbrellaService.available());
    }

    @GetMapping("/slots")
    public ResponseEntity<?> getSlotStatuses(@AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok(umbrellaService.slots(user.id()));
    }

    @PostMapping("/slots/{deviceId}/lock")
    public ResponseEntity<?> lockSlot(@AuthenticationPrincipal AuthenticatedUser user,
                                      @PathVariable @Positive Long deviceId,
                                      @Valid @RequestBody SlotLockRequest request) {
        return ResponseEntity.ok(umbrellaService.lockSlotByAdmin(user.id(), deviceId, request.reason(), request.note()));
    }

    @PostMapping("/loss-reports")
    public ResponseEntity<?> reportLoss(@AuthenticationPrincipal AuthenticatedUser user,
                                        @Valid @RequestBody LossReportRequest request) {
        return ResponseEntity.status(201).body(lossReportService.report(user.id(), request));
    }

    @GetMapping("/loss-reports/me")
    public ResponseEntity<?> myLossReports(@AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok(lossReportService.forUser(user.id()));
    }

    @PostMapping({"/Rental", "/rental"})
    public ResponseEntity<?> rentUmbrella(@AuthenticationPrincipal AuthenticatedUser user,
                                          @Valid @RequestBody RentRequest request) {
        return ResponseEntity.ok(umbrellaService.rentUmbrella(user.id(), request.deviceId()));
    }

    @PostMapping("/return")
    public ResponseEntity<?> returnUmbrella(@AuthenticationPrincipal AuthenticatedUser user,
                                            @Valid @RequestBody RentRequest request) {
        return ResponseEntity.ok(umbrellaService.returnUmbrella(user.id(), request.deviceId()));
    }

    @GetMapping("/me")
    public ResponseEntity<?> getMyRentedUmbrella(@AuthenticationPrincipal AuthenticatedUser user) {
        return ResponseEntity.ok(umbrellaService.myRental(user.id()));
    }
}
