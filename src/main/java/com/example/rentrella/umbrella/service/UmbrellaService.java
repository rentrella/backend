package com.example.rentrella.umbrella.service;

import com.example.rentrella.auth.domain.User;
import com.example.rentrella.auth.repository.UserRepository;
import com.example.rentrella.device.entity.CommandStatus;
import com.example.rentrella.device.entity.CommandType;
import com.example.rentrella.device.entity.DeviceCommand;
import com.example.rentrella.device.repository.DeviceCommandRepository;
import com.example.rentrella.umbrella.dto.RentResponse;
import com.example.rentrella.umbrella.entity.Rental;
import com.example.rentrella.umbrella.entity.Umbrella;
import com.example.rentrella.umbrella.entity.UmbrellaStatus;
import com.example.rentrella.umbrella.repository.RentalRepository;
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

    @Transactional(readOnly = true)
    public Map<String, Object> available() {
        List<Long> deviceIds = umbrellaRepository.findAll().stream()
                .filter(u -> u.getStatus() == UmbrellaStatus.AVAILABLE)
                .map(Umbrella::getDeviceId).toList();
        return Map.of("count", deviceIds.size(), "deviceIds", deviceIds);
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
        user.borrowUmbrella();
        rentalRepository.save(new Rental(user, umbrella));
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
        umbrella.makeAvailable();
        user.returnUmbrella();
        deviceCommandRepository.save(new DeviceCommand(deviceId, CommandType.RETURN, CommandStatus.PENDING));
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
}
