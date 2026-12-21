package com.example.rentrella.inquiry;

import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;

public interface InquiryRepository extends JpaRepository<Inquiry, Long> {
    List<Inquiry> findByCompletedAtIsNullOrCompletedAtAfterOrUserIsNullOrderByCreatedAtDesc(LocalDateTime cutoff);
    List<Inquiry> findByUserIdOrderByCreatedAtDesc(Long userId);
}
