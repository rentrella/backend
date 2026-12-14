package com.example.rentrella.admin.service;

import com.example.rentrella.admin.dto.response.AdminActionResponse;
import com.example.rentrella.admin.dto.response.RentalLogResponse;
import com.example.rentrella.admin.exception.AdminException;
import com.example.rentrella.auth.domain.User;
import com.example.rentrella.auth.repository.UserRepository;
import com.example.rentrella.device.entity.CommandStatus;
import com.example.rentrella.device.entity.Device;
import com.example.rentrella.device.entity.DeviceCommand;
import com.example.rentrella.device.repository.DeviceCommandRepository;
import com.example.rentrella.device.repository.DeviceRepository;
import com.example.rentrella.umbrella.repository.RentalLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AdminService {

    private static final long USER_BAN_DAYS = 7;

    private final DeviceRepository deviceRepository;
    private final DeviceCommandRepository deviceCommandRepository;
    private final RentalLogRepository rentalLogRepository;
    private final UserRepository userRepository;

    @Transactional
    public AdminActionResponse lockUmbrella(Long deviceId, boolean locked) {
        Device device = deviceRepository.findById(deviceId)
                .orElseThrow(() -> new AdminException(HttpStatus.NOT_FOUND,
                        "존재하지 않는 우산 꽂이입니다. deviceId=" + deviceId));

        if (locked) {
            if (device.isBorrowed()) {
                throw new AdminException(HttpStatus.CONFLICT,
                        "대여 중인 우산 꽂이는 잠글 수 없습니다. deviceId=" + deviceId);
            }
            device.lock();
        } else {
            device.unlock();
        }
        deviceRepository.save(device);

        return AdminActionResponse.success();
    }

    @Transactional
    public AdminActionResponse openUmbrellaSlot(Long deviceId) {
        deviceRepository.findById(deviceId)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 우산 꽂이입니다. deviceId=" + deviceId));

        List<DeviceCommand> pendingCommands = deviceCommandRepository.findAllByDeviceIdAndStatus(deviceId, CommandStatus.PENDING);
        pendingCommands.forEach(DeviceCommand::cancel);
        deviceCommandRepository.saveAll(pendingCommands);

        deviceCommandRepository.save(new DeviceCommand(deviceId, CommandStatus.PENDING));

        return AdminActionResponse.of("명령 접수됨");
    }

    @Transactional
    public AdminActionResponse lockUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 유저입니다. userId=" + userId));

        user.changeEndBanned(LocalDate.now().plusDays(USER_BAN_DAYS));
        userRepository.save(user);

        return AdminActionResponse.of("대여 금지 처리 완료");
    }

    public List<RentalLogResponse> getRentalLogs() {
        return rentalLogRepository.findAllByOrderByLogIdDesc().stream()
                .map(RentalLogResponse::of)
                .toList();
    }
}
