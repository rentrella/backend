package com.example.rentrella.umbrella.dto;

import com.example.rentrella.umbrella.entity.LockReason;
import com.example.rentrella.umbrella.entity.Umbrella;
import com.example.rentrella.umbrella.entity.UmbrellaStatus;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;

/**
 * @param opening  대여·반납 요청을 받은 기기가 칸을 열었다고 보고하기를 기다리는 중인지(대기 중인 RENT·RETURN 명령이 있는지)
 * @param closing  대여·반납으로 열린 칸이 자동으로 닫히기를 기다리는 중인지(대기 중인 CLOSE 명령이 있는지)
 * @param closesAt 닫기 명령을 기기에 전달할 수 있게 되는 시각. 닫히는 중이 아니면 null
 * @param managed  관리자가 강제로 열거나 닫은 뒤 아직 관리 해제를 하지 않았는지. true면 대여와 반납을 할 수 없다
 */
public record SlotStatusResponse(Long deviceId, UmbrellaStatus status, LockReason lockReason, String lockNote,
                                 RentalStatus rentalStatus, String rentalMessage,
                                 boolean opening, boolean closing, LocalDateTime closesAt, boolean managed) {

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

    @JsonProperty("message")
    public String message() {
        if (managed) return "관리자가 관리 중인 칸이에요";
        return switch (status) {
            case AVAILABLE -> "대여 가능합니다.";
            case RENTED -> rentalMessage == null ? "대여 중입니다." : rentalMessage;
            case LOCKED -> lockedMessage();
        };
    }

    private String lockedMessage() {
        if (lockNote != null && !lockNote.isBlank()) return lockNote;
        if (lockReason == null) return "사용할 수 없는 칸이에요";
        return switch (lockReason) {
            case BROKEN -> "고장으로 사용할 수 없어요";
            case NO_UMBRELLA -> "우산이 없어 사용할 수 없어요";
            case MAINTENANCE -> "점검 중이라 사용할 수 없어요";
            case ALL_LOCKED -> "현재 모든 칸이 잠겨 있어요";
            case ETC -> "사용할 수 없는 칸이에요";
        };
    }

    /** @param closesAt 대기 중인 닫기 명령의 전달 예정 시각. closing이 false면 무시한다. */
    public static SlotStatusResponse of(Umbrella umbrella, RentalStatus rentalStatus,
                                        boolean opening, boolean closing, LocalDateTime closesAt) {
        // 대여 중인 칸에 예약된 잠금 사유는 실제로 잠기기 전까지 노출하지 않는다.
        boolean locked = umbrella.getStatus() == UmbrellaStatus.LOCKED;
        // 관리 중인 빈 칸은 managed를 모르는 앱에서도 대여할 수 없는 칸으로 보이도록 LOCKED로 알린다.
        UmbrellaStatus status = umbrella.isManaged() && umbrella.getStatus() == UmbrellaStatus.AVAILABLE
                ? UmbrellaStatus.LOCKED : umbrella.getStatus();
        return new SlotStatusResponse(umbrella.getDeviceId(), status,
                locked ? umbrella.getLockReason() : null, locked ? umbrella.getLockNote() : null,
                rentalStatus, rentalStatus == null ? null : rentalStatus.message,
                opening, closing, closing ? closesAt : null, umbrella.isManaged());
    }
}
