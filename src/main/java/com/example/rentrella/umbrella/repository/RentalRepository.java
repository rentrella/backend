package com.example.rentrella.umbrella.repository;

import com.example.rentrella.umbrella.entity.Rental;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface RentalRepository extends JpaRepository<Rental, Long> {
    Optional<Rental> findByUserIdAndReturnedAtIsNull(Long userId);
    List<Rental> findByReturnedAtIsNullAndRentedAtBefore(LocalDateTime cutoff);
    List<Rental> findAllByOrderByRentedAtDesc();
    long countByUserId(Long userId);
}
