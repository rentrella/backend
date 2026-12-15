package com.example.rentrella.umbrella.repository;

import com.example.rentrella.umbrella.entity.LossReport;
import com.example.rentrella.umbrella.entity.LossReportCategory;
import com.example.rentrella.umbrella.entity.LossReportStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface LossReportRepository extends JpaRepository<LossReport, Long> {
    boolean existsByRentalIdAndCategoryAndStatusNot(
            Long rentalId, LossReportCategory category, LossReportStatus status);
    List<LossReport> findByReporterIdOrderByCreatedAtDesc(Long userId);
    @EntityGraph(attributePaths = {"reporter", "rental.umbrella"})
    List<LossReport> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {"reporter", "rental.umbrella"})
    List<LossReport> findByCategoryOrderByCreatedAtDesc(LossReportCategory category);
}
