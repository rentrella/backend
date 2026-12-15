package com.example.rentrella.umbrella.service;

import com.example.rentrella.umbrella.dto.LossReportRequest;
import com.example.rentrella.umbrella.dto.LossReportResponse;
import com.example.rentrella.umbrella.entity.LossReport;
import com.example.rentrella.umbrella.entity.LossReportCategory;
import com.example.rentrella.umbrella.entity.LossReportStatus;
import com.example.rentrella.umbrella.repository.LossReportRepository;
import com.example.rentrella.umbrella.repository.RentalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LossReportService {
    private final LossReportRepository reports;
    private final RentalRepository rentals;

    @Transactional
    public LossReportResponse report(Long userId, LossReportRequest request) {
        var rental = rentals.findByIdForUpdate(request.rentalId())
                .orElseThrow(() -> new IllegalArgumentException("대여 내역을 찾을 수 없습니다."));
        if (!rental.getUser().getId().equals(userId)) throw new IllegalArgumentException("본인의 대여만 신고할 수 있습니다.");
        if (rental.getReturnedAt() != null) throw new IllegalStateException("반납된 대여는 분실 신고할 수 없습니다.");
        if (reports.existsByRentalIdAndCategoryAndStatusNot(rental.getId(), request.category(), LossReportStatus.RESOLVED)) {
            throw new IllegalStateException("처리 중인 분실 신고가 이미 있습니다.");
        }
        var report = new LossReport(rental, rental.getUser(), request.description().trim(), request.category());
        return LossReportResponse.of(reports.save(report));
    }

    @Transactional(readOnly = true)
    public List<LossReportResponse> forUser(Long userId) {
        return reports.findByReporterIdOrderByCreatedAtDesc(userId).stream().map(LossReportResponse::of).toList();
    }

    @Transactional(readOnly = true)
    public List<LossReportResponse> all(LossReportCategory category) {
        var results = category == null
                ? reports.findAllByOrderByCreatedAtDesc()
                : reports.findByCategoryOrderByCreatedAtDesc(category);
        return results.stream().map(LossReportResponse::forAdmin).toList();
    }

    @Transactional
    public LossReportResponse update(Long id, LossReportStatus status, String note) {
        LossReport report = reports.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("분실 신고를 찾을 수 없습니다."));
        report.updateStatus(status, note);
        return LossReportResponse.forAdmin(report);
    }
}
