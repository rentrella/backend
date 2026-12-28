package com.example.rentrella.admin;

import com.example.rentrella.alarm.NotificationService;
import com.example.rentrella.auth.domain.User;
import com.example.rentrella.auth.repository.UserRepository;
import com.example.rentrella.device.entity.CommandStatus;
import com.example.rentrella.device.entity.CommandType;
import com.example.rentrella.device.entity.DeviceCommand;
import com.example.rentrella.device.repository.DeviceCommandRepository;
import com.example.rentrella.device.repository.DeviceRepository;
import com.example.rentrella.admin.dto.response.RentalLogResponse;
import com.example.rentrella.admin.dto.response.AdminStudentResponse;
import org.springframework.data.domain.Sort;
import com.example.rentrella.inquiry.InquiryService;
import com.example.rentrella.inquiry.InquiryResponse;
import com.example.rentrella.umbrella.entity.LockReason;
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
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.time.LocalDateTime;
import com.example.rentrella.admin.dto.response.OverdueRentalResponse;
import com.example.rentrella.umbrella.entity.Rental;

@Service
@RequiredArgsConstructor
public class AdminService {
    private final InquiryService inquiries;
    private final RentalRepository rentals;
    private final UmbrellaRepository umbrellas;
    private final UserRepository users;
    private final DeviceCommandRepository commands;
    private final NotificationService notifications;
    private final DeviceRepository devices;
    private final RentalLogRepository legacyLogs;

    public List<InquiryResponse> inquiries() { return inquiries.visible(); }

    @Transactional(readOnly = true)
    public List<AdminStudentResponse> students() {
        return users.findAll(Sort.by("studentNumber", "name", "id")).stream()
                .map(AdminStudentResponse::of)
                .toList();
    }
    public void completeInquiry(Long id) { inquiries.complete(id); }
    public InquiryResponse answerInquiry(Long id, String content) { return inquiries.answer(id, content); }

    @Transactional(readOnly = true)
    public List<OverdueRentalResponse> overdueRentals() {
        LocalDateTime now = LocalDateTime.now();
        return rentals.findByReturnedAtIsNullAndRentedAtBefore(now.minusWeeks(1)).stream()
                .map(rental -> OverdueRentalResponse.of(rental, now))
                .toList();
    }

    @Transactional
    public void remindOverdue(Long rentalId) {
        Rental rental = activeOverdue(rentalId);
        notifications.create(rental.getUser(), rental, "OVERDUE", "우산 반납 기한이 지났습니다. 반납해 주세요.",
                "overdue-manual:" + rentalId + ":" + java.util.UUID.randomUUID());
    }

    @Transactional
    public OverdueRentalResponse reviewOverdue(Long rentalId, String note) {
        Rental rental = activeOverdue(rentalId);
        rental.reviewOverdue(note);
        return OverdueRentalResponse.of(rental, LocalDateTime.now());
    }

    private Rental activeOverdue(Long rentalId) {
        Rental rental = rentals.findByIdForUpdate(rentalId)
                .orElseThrow(() -> new IllegalArgumentException("대여 내역을 찾을 수 없습니다."));
        if (rental.getReturnedAt() != null || !rental.getRentedAt().isBefore(LocalDateTime.now().minusWeeks(1))) {
            throw new IllegalStateException("현재 연체 중인 대여가 아닙니다.");
        }
        return rental;
    }

    @Transactional(readOnly = true)
    public List<RentalLogResponse> rentalEvents() {
        return legacyLogs.findAllByOrderByLogIdDesc().stream().map(RentalLogResponse::of).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> rentalLogs() {
        return rentals.findAllByOrderByRentedAtDesc().stream().map(r -> {
            Map<String, Object> item = new java.util.HashMap<>();
            item.put("id", r.getId());
            item.put("userId", r.getUser().getId());
            item.put("studentNumber", r.getUser().getStudentNumber());
            item.put("deviceId", r.getUmbrella().getDeviceId());
            item.put("rentedAt", r.getRentedAt());
            item.put("returnedAt", r.getReturnedAt());
            item.put("rentalMinutes", java.time.Duration.between(r.getRentedAt(),
                    r.getReturnedAt() == null ? java.time.LocalDateTime.now() : r.getReturnedAt()).toMinutes());
            return item;
        }).toList();
    }

    @Transactional
    public void lockUmbrella(Long deviceId, boolean locked) {
        lockUmbrella(deviceId, locked, null, null);
    }

    /**
     * reason을 생략하고 잠그면 ETC로 저장한다. 잠금 해제 시 사유와 메모는 비운다.
     * 대여 중인 칸도 즉시 잠그며, 잠금을 해제할 때 진행 중인 대여를 반납 처리한다.
     */
    @Transactional
    public void lockUmbrella(Long deviceId, boolean locked, LockReason reason, String note) {
        Umbrella umbrella = umbrellas.findByDeviceIdForUpdate(deviceId)
                .orElseThrow(() -> new IllegalArgumentException("우산 칸을 찾을 수 없습니다."));
        if (locked) {
            umbrella.lock(reason == null ? LockReason.ETC : reason, note);
            devices.findById(deviceId).ifPresent(device -> device.setLocked(true));
        } else {
            unlockSlot(umbrella);
        }
    }

    @Transactional
    public void lockAll(boolean locked) {
        for (Umbrella umbrella : umbrellas.findAllForUpdate()) {
            if (!locked) {
                unlockSlot(umbrella);
            } else if (umbrella.getStatus() != UmbrellaStatus.LOCKED) {
                umbrella.lock(LockReason.ALL_LOCKED, null);
                devices.findById(umbrella.getDeviceId()).ifPresent(device -> device.setLocked(true));
            }
        }
    }

    private void unlockSlot(Umbrella umbrella) {
        // 기존 전체 잠금으로 반납 후 잠금이 예약된 칸도 해제 대상이다.
        if (umbrella.getStatus() != UmbrellaStatus.LOCKED && umbrella.getLockReason() == null) return;

        Long deviceId = umbrella.getDeviceId();
        rentals.findByUmbrellaAndReturnedAtIsNull(umbrella).ifPresent(rental -> {
            rental.complete();
            rental.getUser().returnUmbrella();
            legacyLogs.save(new RentalLog(rental.getUser().getId(), deviceId, RentalStatus.RETURN));
        });
        commands.findAllByDeviceIdAndStatus(deviceId, CommandStatus.PENDING).stream()
                .filter(command -> command.getType() == CommandType.RENT)
                .forEach(DeviceCommand::cancel);
        devices.findById(deviceId).ifPresent(device -> {
            device.returnUmbrella();
            device.setLocked(false);
        });
        umbrella.makeAvailable();
    }

    @Transactional
    public void lockUser(Long userId, LocalDate endBanned) {
        User user = users.findByIdForUpdate(userId)
                .orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다."));
        user.changeEndBanned(endBanned == null ? LocalDate.now().plusDays(7) : endBanned);
    }

    /** 대여·잠금 상태와 관계없이 칸을 연다. 자동 닫힘을 예약하지 않으므로 닫기 명령이 올 때까지 열려 있다. 칸은 관리 상태가 된다. */
    @Transactional
    public void open(Long deviceId) {
        replacePendingCommands(deviceId, new DeviceCommand(deviceId, CommandType.OPEN, CommandStatus.PENDING));
    }

    /** 대여·잠금 상태와 관계없이 칸을 바로 닫는다. 대여와 잠금 상태는 바꾸지 않고, 칸은 관리 상태가 된다. */
    @Transactional
    public void close(Long deviceId) {
        replacePendingCommands(deviceId, DeviceCommand.closeAt(deviceId, LocalDateTime.now()));
    }

    /** 관리 상태를 끝내 사용자가 다시 대여·반납할 수 있게 한다. 기기에는 명령을 보내지 않으며, 이미 해제된 칸이면 그대로 둔다. */
    @Transactional
    public void release(Long deviceId) {
        umbrellas.findByDeviceIdForUpdate(deviceId)
                .orElseThrow(() -> new IllegalArgumentException("우산 칸을 찾을 수 없습니다."))
                .stopManaging();
    }

    /** 대기 중인 명령(자동 닫힘 예약 포함)을 모두 취소하고 관리자 명령만 남긴 뒤 관리 상태로 바꾼다. 대여·반납과 겹치지 않게 칸을 잠그고 처리한다. */
    private void replacePendingCommands(Long deviceId, DeviceCommand command) {
        umbrellas.findByDeviceIdForUpdate(deviceId)
                .orElseThrow(() -> new IllegalArgumentException("우산 칸을 찾을 수 없습니다."))
                .startManaging();
        List<DeviceCommand> pending = commands.findAllByDeviceIdAndStatus(deviceId, CommandStatus.PENDING);
        pending.forEach(DeviceCommand::cancel);
        commands.saveAll(pending);
        commands.save(command);
    }

    @Transactional
    public void message(Long userId, String text) {
        User user = users.findById(userId).orElseThrow(() -> new IllegalArgumentException("사용자를 찾을 수 없습니다."));
        notifications.create(user, "ADMIN_MESSAGE", text, "message:" + java.util.UUID.randomUUID());
    }

    @Transactional
    public int broadcastMessage(String text) {
        List<User> students = users.findAll();
        String eventKey = "broadcast:" + java.util.UUID.randomUUID() + ":";
        for (User student : students) {
            notifications.create(student, "ADMIN_MESSAGE", text, eventKey + student.getId());
        }
        return students.size();
    }
}
