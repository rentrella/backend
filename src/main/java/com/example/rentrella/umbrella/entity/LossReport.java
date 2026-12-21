package com.example.rentrella.umbrella.entity;

import com.example.rentrella.auth.domain.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;
import java.time.LocalDateTime;

@Entity
@Table(name = "umbrella_loss_reports")
@Getter
@NoArgsConstructor
public class LossReport {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "rental_id")
    private Rental rental;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reporter_user_id")
    private User reporter;
    private Long reportedDeviceId;
    @Column(nullable = false, length = 1000)
    private String description;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @ColumnDefault("'UMBRELLA'")
    private LossReportCategory category;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private LossReportStatus status = LossReportStatus.OPEN;
    @Column(length = 1000)
    private String resolutionNote;
    @Column(nullable = false)
    private LocalDateTime createdAt;
    private LocalDateTime resolvedAt;

    public LossReport(Rental rental, User reporter, String description, LossReportCategory category) {
        this.rental = rental;
        this.reporter = reporter;
        this.reportedDeviceId = rental.getUmbrella().getDeviceId();
        this.description = description;
        this.category = category;
        this.createdAt = LocalDateTime.now();
    }

    public void detachAccount() {
        if (rental != null) {
            reportedDeviceId = rental.getUmbrella().getDeviceId();
        }
        rental = null;
        reporter = null;
    }

    public void updateStatus(LossReportStatus next, String note) {
        if (status == LossReportStatus.RESOLVED) throw new IllegalStateException("이미 종결된 분실 신고입니다.");
        if (next == LossReportStatus.OPEN) throw new IllegalArgumentException("신고를 다시 접수 상태로 변경할 수 없습니다.");
        if (next == LossReportStatus.RESOLVED && (note == null || note.isBlank())) {
            throw new IllegalArgumentException("종결 사유가 필요합니다.");
        }
        this.status = next;
        this.resolutionNote = note == null ? null : note.trim();
        if (next == LossReportStatus.RESOLVED) this.resolvedAt = LocalDateTime.now();
    }
}
