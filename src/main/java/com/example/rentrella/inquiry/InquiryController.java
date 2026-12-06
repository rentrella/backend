package com.example.rentrella.inquiry;

import com.example.rentrella.auth.security.AuthenticatedUser;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/inquiry")
@RequiredArgsConstructor
public class InquiryController {
    private final InquiryService service;

    @PostMapping
    public ResponseEntity<?> createInquiry(@AuthenticationPrincipal AuthenticatedUser user,
                                           @Valid @RequestBody InquiryRequest request) {
        return ResponseEntity.ok(service.create(user.id(), request));
    }
}
