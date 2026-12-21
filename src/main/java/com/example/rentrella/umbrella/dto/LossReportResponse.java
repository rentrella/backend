package com.example.rentrella.umbrella.dto;

import com.example.rentrella.umbrella.entity.LossReport;
import com.example.rentrella.umbrella.entity.LossReportCategory;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.example.rentrella.umbrella.entity.LossReportStatus;
import java.time.LocalDateTime;

public record LossReportResponse(Long id, Long rentalId, Long userId, Long deviceId,
                                 String description, LossReportStatus status,
                                 String resolutionNote, LocalDateTime createdAt, LocalDateTime resolvedAt,
                                 LossReportCategory category,
                                 @JsonInclude(JsonInclude.Include.NON_NULL) Reporter reporter) {

    public record Reporter(String name, String studentNumber, String email) {}

    public static LossReportResponse of(LossReport report) {
        return of(report, null);
    }

    public static LossReportResponse forAdmin(LossReport report) {
        var user = report.getReporter();
        return of(report, user == null ? null : new Reporter(user.getName(), user.getStudentNumber(), user.getEmail()));
    }

    private static LossReportResponse of(LossReport report, Reporter reporter) {
        return new LossReportResponse(report.getId(), report.getRental() == null ? null : report.getRental().getId(),
                report.getReporter() == null ? null : report.getReporter().getId(),
                report.getRental() == null ? report.getReportedDeviceId() : report.getRental().getUmbrella().getDeviceId(),
                report.getDescription(), report.getStatus(), report.getResolutionNote(),
                report.getCreatedAt(), report.getResolvedAt(), report.getCategory(), reporter);
    }
}
