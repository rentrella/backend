package com.example.rentrella.device.service;

import com.example.rentrella.device.dto.CompleteCommandResponse;
import com.example.rentrella.device.dto.PollResponse;
import com.example.rentrella.device.entity.CommandStatus;
import com.example.rentrella.device.entity.CommandType;
import com.example.rentrella.device.entity.DeviceCommand;
import com.example.rentrella.device.repository.DeviceCommandRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class DeviceService {

    private final DeviceCommandRepository deviceCommandRepository;
    private final long autoCloseSeconds;

    /** @param autoCloseSeconds 대여로 열린 칸을 자동으로 닫기까지의 시간(초). 0 이하면 자동 닫힘을 끈다. */
    public DeviceService(DeviceCommandRepository deviceCommandRepository,
                         @Value("${app.device.auto-close-seconds:60}") long autoCloseSeconds) {
        this.deviceCommandRepository = deviceCommandRepository;
        this.autoCloseSeconds = autoCloseSeconds;
    }

    public PollResponse pollLatestCommand(Long deviceId) {
        return deviceCommandRepository.findNextDeliverable(deviceId, LocalDateTime.now())
                .map(PollResponse::of)
                .orElseGet(PollResponse::none);
    }

    @Transactional
    public CompleteCommandResponse completeCommand(Long commandId) {
        DeviceCommand command = deviceCommandRepository.findById(commandId)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 명령입니다. commandId=" + commandId));

        if (command.getStatus() != CommandStatus.PENDING) {
            throw new IllegalStateException("이미 처리된 명령입니다. status=" + command.getStatus());
        }

        command.complete();
        deviceCommandRepository.save(command);

        // 기기가 대여 칸을 열었다고 보고한 시점부터 센다. 그 전에 반납·열기 요청이 오면 대기 명령과 함께 취소된다.
        if (command.getType() == CommandType.RENT && autoCloseSeconds > 0) {
            deviceCommandRepository.save(DeviceCommand.closeAt(
                    command.getDeviceId(), LocalDateTime.now().plusSeconds(autoCloseSeconds)));
        }

        return CompleteCommandResponse.success();
    }
}
