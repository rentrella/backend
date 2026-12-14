package com.example.rentrella.umbrella.dto;

import com.example.rentrella.umbrella.entity.LockReason;
import com.example.rentrella.umbrella.entity.Rental;
import com.example.rentrella.umbrella.entity.Umbrella;
import com.example.rentrella.umbrella.entity.UmbrellaStatus;

import java.time.LocalDateTime;

/**
 * 우산 칸 하나의 상태. message는 상태와 상관없이 화면에 그대로 표시할 문장이다.
 * lockReason은 잠긴 칸에서만 값이 있다(아이콘 등 구분용).
 */
public record SlotStatusResponse(Long deviceId, UmbrellaStatus status, LockReason lockReason, String message) {

    private static final String AVAILABLE_MESSAGE = "대여 가능합니다.";

    /**
     * @param rental 이 칸의 반납 전 대여. 대여 중이 아니면 null.
     */
    public static SlotStatusResponse of(Umbrella umbrella, Rental rental, LocalDateTime now) {
        UmbrellaStatus status = umbrella.getStatus();
        if (status == UmbrellaStatus.LOCKED) {
            return new SlotStatusResponse(umbrella.getDeviceId(), status, umbrella.getLockReason(), lockedMessage(umbrella));
        }
        if (status == UmbrellaStatus.RENTED) {
            return new SlotStatusResponse(umbrella.getDeviceId(), status, null, rentedMessage(rental, now));
        }
        return new SlotStatusResponse(umbrella.getDeviceId(), status, null, AVAILABLE_MESSAGE);
    }

    private static String rentedMessage(Rental rental, LocalDateTime now) {
        if (rental == null) return "대여 중입니다.";
        String name = rental.getUser().getName();
        boolean overdue = !now.isBefore(rental.getRentedAt().plusWeeks(1));
        return overdue ? name + "님의 반납이 지연되고 있어요" : name + "님께서 우산을 사용하고 있어요";
    }

    /** 잠글 때 입력한 메모가 있으면 그대로, 없으면 사유별 기본 문구. */
    private static String lockedMessage(Umbrella umbrella) {
        String note = umbrella.getLockNote();
        if (note != null && !note.isBlank()) return note;
        LockReason reason = umbrella.getLockReason();
        if (reason == null) return "사용할 수 없는 칸이에요";
        return switch (reason) {
            case BROKEN -> "고장으로 사용할 수 없어요";
            case NO_UMBRELLA -> "우산이 없어 사용할 수 없어요";
            case MAINTENANCE -> "점검 중이라 사용할 수 없어요";
            case ALL_LOCKED -> "현재 모든 칸이 잠겨 있어요";
            case ETC -> "사용할 수 없는 칸이에요";
        };
    }
}
