package com.example.rentrella.umbrella.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "umbrella")
@Getter
@NoArgsConstructor
public class Umbrella {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Long deviceId;

    @Enumerated(EnumType.STRING)
    private UmbrellaStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "lock_reason", length = 20)
    private LockReason lockReason;

    @Column(name = "lock_note")
    private String lockNote;

    @Column(insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    public Umbrella(Long deviceId, UmbrellaStatus status) {
        this.deviceId = deviceId;
        this.status = status;
    }

    public void rent() {
        this.status = UmbrellaStatus.RENTED;
    }

    public void makeAvailable() {
        this.status = UmbrellaStatus.AVAILABLE;
        this.lockReason = null;
        this.lockNote = null;
    }

    /**
     * 대여 중인 칸에 "반납되면 이 사유로 잠근다"를 예약한다. 상태는 RENTED 그대로이며,
     * 반납 시 {@link #lock()}이 이 사유를 사용한다.
     */
    public void reserveLock(LockReason reason) {
        if (this.status == UmbrellaStatus.RENTED) {
            this.lockReason = reason;
            this.lockNote = null;
        }
    }

    /** 사유를 바꾸지 않고 잠근다(예약된 사유가 있으면 그 사유). 기존 사유가 없으면 ETC. */
    public void lock() {
        lock(this.lockReason == null ? LockReason.ETC : this.lockReason, this.lockNote);
    }

    public void lock(LockReason reason, String note) {
        this.status = UmbrellaStatus.LOCKED;
        this.lockReason = reason;
        this.lockNote = note;
    }

    public void unlock() {
        if (this.status == UmbrellaStatus.LOCKED) this.status = UmbrellaStatus.AVAILABLE;
        this.lockReason = null;
        this.lockNote = null;
    }
}
