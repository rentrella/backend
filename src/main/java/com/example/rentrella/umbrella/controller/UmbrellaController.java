package com.example.rentrella.umbrella.controller;

import com.example.rentrella.auth.security.AuthenticatedUser;
import com.example.rentrella.umbrella.dto.RentRequest;
import com.example.rentrella.umbrella.service.UmbrellaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/umbrella")
@RequiredArgsConstructor
public class UmbrellaController {
    private final UmbrellaService umbrellaService;

    @GetMapping
    public ResponseEntity<?> getAvailableUmbrellas() {
        return ResponseEntity.ok(umbrellaService.available());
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
