package com.example.rentrella.umbrella.dto;

import com.example.rentrella.umbrella.entity.LockReason;
import com.example.rentrella.umbrella.entity.Umbrella;
import com.example.rentrella.umbrella.entity.UmbrellaStatus;

public record SlotStatusResponse(Long deviceId, UmbrellaStatus status, LockReason lockReason, String lockNote) {

    public static SlotStatusResponse of(Umbrella umbrella) {
        // 대여 중인 칸에 예약된 잠금 사유는 실제로 잠기기 전까지 노출하지 않는다.
        boolean locked = umbrella.getStatus() == UmbrellaStatus.LOCKED;
        return new SlotStatusResponse(umbrella.getDeviceId(), umbrella.getStatus(),
                locked ? umbrella.getLockReason() : null, locked ? umbrella.getLockNote() : null);
    }
}
