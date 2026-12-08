package com.example.rentrella.alarm;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Entity
@Table(name = "push_deliveries",
        uniqueConstraints = @UniqueConstraint(columnNames = {"notification_id", "token_hash"}),
        indexes = @Index(columnList = "status, attempts"))
@Getter
@NoArgsConstructor
public class PushDelivery {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Notification notification;
    @Column(name = "token_hash", nullable = false, length = 64)
    private String tokenHash;
    @Column(nullable = false, length = 2048)
    private String token;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PushDeliveryStatus status = PushDeliveryStatus.PENDING;
    @Column(nullable = false)
    private int attempts;
    @Column(length = 500)
    private String lastError;
    private LocalDateTime sentAt;

    public PushDelivery(Notification notification, String token, String tokenHash) {
        this.notification = notification;
        this.token = token;
        this.tokenHash = tokenHash;
    }

    public void sent() {
        attempts++;
        status = PushDeliveryStatus.SENT;
        sentAt = LocalDateTime.now();
        lastError = null;
    }

    public void failed(String reason) {
        attempts++;
        lastError = reason == null ? null : reason.substring(0, Math.min(500, reason.length()));
        if (attempts >= 5) status = PushDeliveryStatus.FAILED;
    }

    public void cancel() {
        status = PushDeliveryStatus.FAILED;
        lastError = "푸시 대상이 등록되지 않았거나 알림이 꺼져 있습니다.";
    }
}
