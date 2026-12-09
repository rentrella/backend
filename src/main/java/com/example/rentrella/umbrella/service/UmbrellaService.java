package com.example.rentrella.umbrella.service;

import com.example.rentrella.auth.domain.User;
import com.example.rentrella.alarm.NotificationService;
import com.example.rentrella.auth.repository.UserRepository;
import com.example.rentrella.device.entity.CommandStatus;
import com.example.rentrella.device.entity.CommandType;
import com.example.rentrella.device.entity.DeviceCommand;
import com.example.rentrella.device.repository.DeviceCommandRepository;
import com.example.rentrella.device.repository.DeviceRepository;
import com.example.rentrella.umbrella.dto.RentResponse;
import com.example.rentrella.umbrella.dto.SlotStatusResponse;
import com.example.rentrella.umbrella.entity.Rental;
import com.example.rentrella.umbrella.entity.RentalLog;
import com.example.rentrella.umbrella.entity.RentalStatus;
import com.example.rentrella.umbrella.entity.Umbrella;
import com.example.rentrella.umbrella.entity.UmbrellaStatus;
import com.example.rentrella.umbrella.repository.RentalRepository;
import com.example.rentrella.umbrella.repository.RentalLogRepository;
import com.example.rentrella.umbrella.repository.UmbrellaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class UmbrellaService {
    private final UmbrellaRepository umbrellaRepository;
    private final RentalRepository rentalRepository;
    private final UserRepository userRepository;
    private final DeviceCommandRepository deviceCommandRepository;
    private final DeviceRepository deviceRepository;
    private final RentalLogRepository rentalLogRepository;
    private final NotificationService notifications;

    @Transactional(readOnly = true)
    public Map<String, Object> available() {
        List<Long> deviceIds = umbrellaRepository.findAll().stream()
                .filter(u -> u.getStatus() == UmbrellaStatus.AVAILABLE)
                .map(Umbrella::getDeviceId).toList();
        return Map.of("count", deviceIds.size(), "deviceIds", deviceIds);
    }

    @Transactional(readOnly = true)
    public List<SlotStatusResponse> slots() {
        return umbrellaRepository.findAll().stream()
                .map(umbrella -> new SlotStatusResponse(umbrella.getDeviceId(), umbrella.getStatus()))
                .sorted(java.util.Comparator.comparing(SlotStatusResponse::deviceId))
                .toList();
    }

    @Transactional
    public RentResponse rentUmbrella(Long userId, Long deviceId) {
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다."));
        if (user.isHasBorrowedUmbrella() || rentalRepository.findByUserIdAndReturnedAtIsNull(userId).isPresent()) {
            throw new IllegalStateException("이미 대여 중입니다.");
        }
        if (user.getEndBanned() != null && !user.getEndBanned().isBefore(java.time.LocalDate.now())) {
            throw new IllegalStateException("대여 제한 기간입니다.");
        }
        Umbrella umbrella = umbrellaRepository.findByDeviceIdForUpdate(deviceId)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 우산 칸입니다."));
        if (umbrella.getStatus() != UmbrellaStatus.AVAILABLE) {
            throw new IllegalStateException("대여할 수 없는 칸입니다.");
        }
        umbrella.rent();
        deviceRepository.findById(deviceId).ifPresent(device -> {
            if (!device.isAvailable()) throw new IllegalStateException("기기에서 대여할 수 없는 칸입니다.");
            device.borrow();
        });
        user.borrowUmbrella();
        rentalRepository.save(new Rental(user, umbrella));
        rentalLogRepository.save(new RentalLog(userId, deviceId, RentalStatus.BORROW));
        cancelPendingCommands(deviceId);
        deviceCommandRepository.save(new DeviceCommand(deviceId, CommandType.RENT, CommandStatus.PENDING));
        return RentResponse.accepted();
    }

    @Transactional
    public RentResponse returnUmbrella(Long userId, Long deviceId) {
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다."));
        Rental rental = rentalRepository.findByUserIdAndReturnedAtIsNull(userId)
                .orElseThrow(() -> new IllegalStateException("대여 중인 우산이 없습니다."));
        if (!rental.getUmbrella().getDeviceId().equals(deviceId)) {
            throw new IllegalArgumentException("대여한 칸과 반납 칸이 다릅니다.");
        }
        Umbrella umbrella = umbrellaRepository.findByDeviceIdForUpdate(deviceId)
                .orElseThrow(() -> new IllegalArgumentException("우산 칸을 찾을 수 없습니다."));
        rental.complete();
        boolean deviceLocked = deviceRepository.findById(deviceId).map(device -> {
            device.returnUmbrella();
            return device.isLocked();
        }).orElse(false);
        if (deviceLocked) umbrella.lock(); else umbrella.makeAvailable();
        user.returnUmbrella();
        rentalLogRepository.save(new RentalLog(userId, deviceId, RentalStatus.RETURN));
        cancelPendingCommands(deviceId);
        deviceCommandRepository.save(new DeviceCommand(deviceId, CommandType.RETURN, CommandStatus.PENDING));
        notifications.create(user, rental, "RETURNED", "우산 반납이 처리되었습니다.", "returned:" + rental.getId());
        return RentResponse.accepted();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> myRental(Long userId) {
        return rentalRepository.findByUserIdAndReturnedAtIsNull(userId)
                .<Map<String, Object>>map(r -> Map.of("hasRental", true, "deviceId", r.getUmbrella().getDeviceId()))
                .orElseGet(() -> {
                    Map<String, Object> result = new java.util.HashMap<>();
                    result.put("hasRental", false);
                    result.put("deviceId", null);
                    return result;
                });
    }

    private void cancelPendingCommands(Long deviceId) {
        List<DeviceCommand> pending = deviceCommandRepository.findAllByDeviceIdAndStatus(deviceId, CommandStatus.PENDING);
        pending.forEach(DeviceCommand::cancel);
        deviceCommandRepository.saveAll(pending);
    }
}
