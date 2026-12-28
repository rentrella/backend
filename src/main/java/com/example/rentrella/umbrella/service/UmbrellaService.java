package com.example.rentrella.umbrella.service;

import com.example.rentrella.auth.domain.User;
import com.example.rentrella.auth.exception.AuthException;
import com.example.rentrella.alarm.NotificationService;
import com.example.rentrella.auth.repository.UserRepository;
import com.example.rentrella.device.entity.CommandStatus;
import com.example.rentrella.device.entity.CommandType;
import com.example.rentrella.device.entity.DeviceCommand;
import com.example.rentrella.device.repository.DeviceCommandRepository;
import com.example.rentrella.device.repository.DeviceRepository;
import com.example.rentrella.umbrella.dto.RentResponse;
import com.example.rentrella.umbrella.dto.SlotStatusResponse;
import com.example.rentrella.umbrella.dto.response.MyRentalResponse;
import com.example.rentrella.umbrella.dto.response.MyUmbrellaStatus;
import com.example.rentrella.auth.domain.UserRole;
import com.example.rentrella.umbrella.entity.LockReason;
import com.example.rentrella.umbrella.entity.Rental;
import com.example.rentrella.umbrella.entity.RentalLog;
import com.example.rentrella.umbrella.entity.RentalStatus;
import com.example.rentrella.umbrella.entity.Umbrella;
import com.example.rentrella.umbrella.entity.UmbrellaStatus;
import com.example.rentrella.umbrella.repository.RentalRepository;
import com.example.rentrella.umbrella.repository.RentalRepository.ActiveSlotRental;
import com.example.rentrella.umbrella.repository.RentalLogRepository;
import com.example.rentrella.umbrella.repository.UmbrellaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class UmbrellaService {
    /** 대여·반납으로 칸을 여는 명령. 대기 중이면 그 칸은 열리는 중이다. 관리자 열기(OPEN)는 포함하지 않는다. */
    private static final List<String> OPENING_TYPES = List.of(CommandType.RENT.name(), CommandType.RETURN.name());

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
                .filter(u -> u.getStatus() == UmbrellaStatus.AVAILABLE && !u.isManaged())
                .map(Umbrella::getDeviceId).toList();
        return Map.of("count", deviceIds.size(), "deviceIds", deviceIds);
    }

    @Transactional(readOnly = true)
    public List<SlotStatusResponse> slots(Long viewerId) {
        List<Umbrella> slots = umbrellaRepository.findAll();
        Map<Long, ActiveSlotRental> activeRentals = new HashMap<>();
        if (slots.stream().anyMatch(slot -> slot.getStatus() != UmbrellaStatus.AVAILABLE)) {
            rentalRepository.findActiveSlotRentals()
                    .forEach(rental -> activeRentals.putIfAbsent(rental.getDeviceId(), rental));
        }
        LocalDateTime overdueCutoff = LocalDateTime.now().minusWeeks(1);
        Set<Long> opening = openingDeviceIds();
        Map<Long, LocalDateTime> closing = pendingCloseTimes();
        return slots.stream()
                .map(slot -> SlotStatusResponse.of(slot, slotRentalStatus(
                        slot, activeRentals.get(slot.getDeviceId()), viewerId, overdueCutoff),
                        opening.contains(slot.getDeviceId()),
                        closing.containsKey(slot.getDeviceId()), closing.get(slot.getDeviceId())))
                .sorted(java.util.Comparator.comparing(SlotStatusResponse::deviceId))
                .toList();
    }

    private SlotStatusResponse.RentalStatus slotRentalStatus(
            Umbrella slot, ActiveSlotRental rental, Long viewerId, LocalDateTime overdueCutoff) {
        if (slot.getStatus() == UmbrellaStatus.AVAILABLE) return null;
        // 잠긴 칸은 대여 중에 잠근 경우에만 대여 기록이 있다.
        if (rental == null) {
            return slot.getStatus() == UmbrellaStatus.RENTED ? SlotStatusResponse.RentalStatus.RENTED : null;
        }
        if (!rental.getRentedAt().isAfter(overdueCutoff)) return SlotStatusResponse.RentalStatus.OVERDUE;
        return rental.getUserId().equals(viewerId)
                ? SlotStatusResponse.RentalStatus.RENTED_BY_ME
                : SlotStatusResponse.RentalStatus.RENTED_BY_OTHER;
    }

    /** 관리자가 칸을 잠그고 운영 알림을 남긴다. 대여 중인 칸도 잠글 수 있고, 대여는 유지되지만 잠금을 풀 때까지 반납할 수 없다. */
    @Transactional
    public SlotStatusResponse lockSlotByAdmin(Long adminId, Long deviceId, LockReason reason, String note) {
        User operator = userRepository.findById(adminId)
                .filter(user -> user.getRole() == UserRole.ADMIN)
                .orElseThrow(() -> new AuthException(HttpStatus.FORBIDDEN, "관리자만 우산 칸을 잠글 수 있습니다."));
        if (reason == LockReason.ALL_LOCKED) {
            throw new IllegalArgumentException("사용할 수 없는 잠금 사유입니다.");
        }
        Umbrella umbrella = umbrellaRepository.findByDeviceIdForUpdate(deviceId)
                .orElseThrow(() -> new IllegalArgumentException("존재하지 않는 우산 칸입니다."));
        if (umbrella.getStatus() == UmbrellaStatus.LOCKED) {
            throw new IllegalStateException("이미 잠긴 칸입니다.");
        }
        umbrella.lock(reason, note);
        deviceRepository.findById(deviceId).ifPresent(device -> device.setLocked(true));

        String message = deviceId + "번 칸이 관리자(" + operator.getEmail() + ")에 의해 잠겼습니다. 사유: " + reason
                + (note == null || note.isBlank() ? "" : " (" + note + ")");
        String eventKey = "slot-locked:" + deviceId + ":" + java.util.UUID.randomUUID();
        userRepository.findAllByRole(UserRole.ADMIN)
                .forEach(admin -> notifications.create(admin, "SLOT_LOCKED", message, eventKey + ":" + admin.getId()));
        Optional<DeviceCommand> close = pendingClose(deviceId);
        ActiveSlotRental rental = rentalRepository.findActiveSlotRentals().stream()
                .filter(active -> active.getDeviceId().equals(deviceId)).findFirst().orElse(null);
        return SlotStatusResponse.of(umbrella,
                slotRentalStatus(umbrella, rental, adminId, LocalDateTime.now().minusWeeks(1)),
                isOpening(deviceId), close.isPresent(),
                close.map(DeviceCommand::getAvailableAt).orElse(null));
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
        requireNotManaged(umbrella);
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
        requireNotManaged(umbrella);
        if (umbrella.getStatus() == UmbrellaStatus.LOCKED) {
            throw new IllegalStateException("칸이 잠겨 있습니다. 관리자가 잠금을 해제하면 반납 처리됩니다.");
        }
        // 대여로 칸이 열려 있는 동안(RENT 명령 대기 또는 자동 닫힘 CLOSE 대기)에는 반납을 받지 않는다.
        // 이 시간에 반납하면 닫기 예약이 취소되고 대여가 바로 끝나 버린다.
        if (deviceCommandRepository.existsByDeviceIdAndStatusAndTypeIn(deviceId, CommandStatus.PENDING,
                List.of(CommandType.RENT.name(), CommandType.CLOSE.name()))) {
            boolean opening = deviceCommandRepository.findFirstByDeviceIdAndStatusAndTypeOrderByIdAsc(
                    deviceId, CommandStatus.PENDING, CommandType.RENT.name()).isPresent();
            throw new IllegalStateException(opening
                    ? "우산 칸이 열리는 중입니다. 칸이 닫힌 뒤에 반납할 수 있습니다."
                    : "우산 칸이 닫힌 뒤에 반납할 수 있습니다.");
        }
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
    public MyRentalResponse myRental(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다."));
        LocalDate today = LocalDate.now();
        LocalDate endBanned = user.getEndBanned();
        boolean locked = endBanned != null && !endBanned.isBefore(today);
        LocalDateTime lockAvailableAt = locked ? endBanned.plusDays(1).atStartOfDay() : null;
        long totalCount = umbrellaRepository.count();
        long availableCount = umbrellaRepository.countByStatusAndManagedFalse(UmbrellaStatus.AVAILABLE);
        return rentalRepository.findByUserIdAndReturnedAtIsNull(userId)
                .map(rental -> {
                    LocalDateTime rentedAt = rental.getRentedAt();
                    LocalDateTime dueAt = rentedAt.plusWeeks(1);
                    MyUmbrellaStatus status = !LocalDateTime.now().isBefore(dueAt)
                            ? MyUmbrellaStatus.OVERDUE : MyUmbrellaStatus.RENTING;
                    Long deviceId = rental.getUmbrella().getDeviceId();
                    Optional<DeviceCommand> close = pendingClose(deviceId);
                    // 잠긴 칸과 관리자가 관리 중인 칸은 모두 반납할 수 없으므로 대여한 사용자에게 똑같이 알린다.
                    Umbrella slot = rental.getUmbrella();
                    String reason = slot.getStatus() == UmbrellaStatus.LOCKED || slot.isManaged() ? "SLOT_LOCKED" : null;
                    return new MyRentalResponse(true, rental.getId(), deviceId, status,
                            rentedAt, dueAt, locked, lockAvailableAt, reason, totalCount, availableCount,
                            isOpening(deviceId), close.isPresent(), close.map(DeviceCommand::getAvailableAt).orElse(null));
                })
                .orElseGet(() -> {
                    MyUmbrellaStatus status = locked || availableCount == 0
                            ? MyUmbrellaStatus.UNAVAILABLE : MyUmbrellaStatus.AVAILABLE;
                    String reason = locked ? "USER_LOCKED"
                            : availableCount == 0 ? "NO_AVAILABLE_UMBRELLA" : null;
                    return new MyRentalResponse(false, null, null, status, null, null,
                            locked, lockAvailableAt, reason, totalCount, availableCount, false, false, null);
                });
    }

    /** 대여·반납 명령이 대기 중인 칸. 기기가 칸을 열었다고 보고하기 전까지 열리는 중으로 본다. */
    private Set<Long> openingDeviceIds() {
        return deviceCommandRepository.findAllByStatusAndTypeIn(CommandStatus.PENDING, OPENING_TYPES).stream()
                .map(DeviceCommand::getDeviceId).collect(Collectors.toSet());
    }

    /** 해당 칸이 열리는 중인지. 기준은 {@link #openingDeviceIds()}와 같다. */
    private boolean isOpening(Long deviceId) {
        return deviceCommandRepository.existsByDeviceIdAndStatusAndTypeIn(
                deviceId, CommandStatus.PENDING, OPENING_TYPES);
    }

    /**
     * 칸별로 대기 중인 자동 닫힘 CLOSE 명령의 전달 예정 시각. 키가 있으면 그 칸은 닫히는 중이다.
     * 예정 시각이 지났어도 기기가 완료를 보고하기 전까지는 닫히는 중으로 본다(반납 차단과 같은 기준).
     */
    private Map<Long, LocalDateTime> pendingCloseTimes() {
        Map<Long, LocalDateTime> closesAt = new HashMap<>();
        deviceCommandRepository.findAllByStatusAndTypeOrderByIdAsc(CommandStatus.PENDING, CommandType.CLOSE.name())
                .forEach(close -> {
                    if (!closesAt.containsKey(close.getDeviceId())) {
                        closesAt.put(close.getDeviceId(), close.getAvailableAt());
                    }
                });
        return closesAt;
    }

    /** 해당 칸에 대기 중인 자동 닫힘 CLOSE 명령. 있으면 칸이 닫히는 중이다. */
    private Optional<DeviceCommand> pendingClose(Long deviceId) {
        return deviceCommandRepository.findFirstByDeviceIdAndStatusAndTypeOrderByIdAsc(
                deviceId, CommandStatus.PENDING, CommandType.CLOSE.name());
    }

    /** 관리자가 관리 해제를 하기 전까지 사용자는 그 칸에서 대여도 반납도 할 수 없다. */
    private static void requireNotManaged(Umbrella umbrella) {
        if (umbrella.isManaged()) {
            throw new IllegalStateException("관리자가 관리 중인 칸입니다. 관리가 끝난 뒤 이용해 주세요.");
        }
    }

    private void cancelPendingCommands(Long deviceId) {
        List<DeviceCommand> pending = deviceCommandRepository.findAllByDeviceIdAndStatus(deviceId, CommandStatus.PENDING);
        pending.forEach(DeviceCommand::cancel);
        deviceCommandRepository.saveAll(pending);
    }
}
