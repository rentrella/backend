package com.example.rentrella.admin.dto.request;

public record LockUmbrellaRequest(Long deviceId, Boolean locked) {

    /** locked를 생략하면 잠금(true)으로 처리한다. */
    public boolean shouldLock() {
        return locked == null || locked;
    }
}
