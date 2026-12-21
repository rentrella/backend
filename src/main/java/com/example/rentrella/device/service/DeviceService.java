package com.example.rentrella.device.service;

import com.example.rentrella.device.dto.CompleteCommandResponse;
import com.example.rentrella.device.dto.PollResponse;
import com.example.rentrella.device.entity.CommandStatus;
import com.example.rentrella.device.entity.DeviceCommand;
import com.example.rentrella.device.repository.DeviceCommandRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class DeviceService {

    private final DeviceCommandRepository deviceCommandRepository;

    public DeviceService(DeviceCommandRepository deviceCommandRepository) {
        this.deviceCommandRepository = deviceCommandRepository;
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

        // 기기는 칸을 연 뒤 스스로 닫고 나서 완료를 보고한다. 서버가 따로 닫기 명령을 보내지 않는다.
        command.complete();
        deviceCommandRepository.save(command);

        return CompleteCommandResponse.success();
    }
}
