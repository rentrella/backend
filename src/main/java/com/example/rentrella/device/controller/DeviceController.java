package com.example.rentrella.device.controller;

import com.example.rentrella.device.dto.CompleteCommandRequest;
import com.example.rentrella.device.service.DeviceService;
import com.example.rentrella.device.service.DeviceApiKey;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/commands")
@RequiredArgsConstructor
public class DeviceController {

    private final DeviceService deviceService;
    private final DeviceApiKey deviceApiKey;

    @GetMapping("/latest")
    public ResponseEntity<?> pollLatestCommand(@RequestParam Long deviceId,
                                               @RequestHeader(value = "X-Device-Key", required = false) String key) {
        deviceApiKey.requireValid(key);
        return ResponseEntity.ok(deviceService.pollLatestCommand(deviceId));
    }

    @PostMapping("/{commandId}/complete")
    public ResponseEntity<?> reportCommandResult(@PathVariable Long commandId, @RequestBody CompleteCommandRequest request,
                                                 @RequestHeader(value = "X-Device-Key", required = false) String key) {
        deviceApiKey.requireValid(key);
        if (request == null || !("done".equalsIgnoreCase(request.status())
                || "success".equalsIgnoreCase(request.status()))) {
            throw new IllegalArgumentException("완료 상태는 done 또는 success여야 합니다.");
        }
        return ResponseEntity.ok(deviceService.completeCommand(commandId));
    }
}
