package com.example.rentrella.device.service;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeviceApiKeyTest {
    @Test
    void 기기_키가_다르면_명령_접근을_거부한다() {
        DeviceApiKey key = new DeviceApiKey();
        ReflectionTestUtils.setField(key, "configuredKey", "correct-secret");
        assertThatThrownBy(() -> key.requireValid("wrong-secret"))
                .isInstanceOf(ResponseStatusException.class);
        key.requireValid("correct-secret");
    }
}
