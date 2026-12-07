package com.example.rentrella.umbrella.repository;

import com.example.rentrella.umbrella.entity.LossReport;
import com.example.rentrella.umbrella.entity.LossReportStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface LossReportRepository extends JpaRepository<LossReport, Long> {
    boolean existsByRentalIdAndStatusNot(Long rentalId, LossReportStatus status);
    List<LossReport> findByReporterIdOrderByCreatedAtDesc(Long userId);
    List<LossReport> findAllByOrderByCreatedAtDesc();
}
