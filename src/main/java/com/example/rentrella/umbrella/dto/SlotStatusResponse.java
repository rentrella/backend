package com.example.rentrella.umbrella.dto;

import com.example.rentrella.umbrella.entity.LockReason;
import com.example.rentrella.umbrella.entity.Umbrella;
import com.example.rentrella.umbrella.entity.UmbrellaStatus;

public record SlotStatusResponse(Long deviceId, UmbrellaStatus status, LockReason lockReason, String lockNote,
                                 RentalStatus rentalStatus, String rentalMessage) {

    public enum RentalStatus {
        RENTED("대여 중입니다."),
        RENTED_BY_ME("내가 대여 중입니다."),
        RENTED_BY_OTHER("다른 사용자가 대여 중입니다."),
        OVERDUE("반납 기한이 지났습니다.");

        private final String message;

        RentalStatus(String message) {
            this.message = message;
        }
    }

    public static SlotStatusResponse of(Umbrella umbrella) {
        return of(umbrella, null);
    }

    public static SlotStatusResponse of(Umbrella umbrella, RentalStatus rentalStatus) {
        // 대여 중인 칸에 예약된 잠금 사유는 실제로 잠기기 전까지 노출하지 않는다.
        boolean locked = umbrella.getStatus() == UmbrellaStatus.LOCKED;
        return new SlotStatusResponse(umbrella.getDeviceId(), umbrella.getStatus(),
                locked ? umbrella.getLockReason() : null, locked ? umbrella.getLockNote() : null,
                rentalStatus, rentalStatus == null ? null : rentalStatus.message);
    }
}
