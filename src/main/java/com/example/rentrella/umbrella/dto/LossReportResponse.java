package com.example.rentrella.umbrella.dto;

import com.example.rentrella.umbrella.entity.LossReport;
import com.example.rentrella.umbrella.entity.LossReportStatus;
import java.time.LocalDateTime;

public record LossReportResponse(Long id, Long rentalId, Long userId, Long deviceId,
                                 String description, LossReportStatus status,
                                 String resolutionNote, LocalDateTime createdAt, LocalDateTime resolvedAt) {
    public static LossReportResponse of(LossReport report) {
        return new LossReportResponse(report.getId(), report.getRental().getId(),
                report.getReporter().getId(), report.getRental().getUmbrella().getDeviceId(),
                report.getDescription(), report.getStatus(), report.getResolutionNote(),
                report.getCreatedAt(), report.getResolvedAt());
    }
}
