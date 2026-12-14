package com.example.rentrella.umbrella.repository;

import com.example.rentrella.umbrella.entity.Rental;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface RentalRepository extends JpaRepository<Rental, Long> {
    Optional<Rental> findByUserIdAndReturnedAtIsNull(Long userId);
    List<Rental> findByReturnedAtIsNullAndRentedAtBefore(LocalDateTime cutoff);
    List<Rental> findAllByOrderByRentedAtDesc();
    long countByUserId(Long userId);

    /** 반납 전 대여 전체(칸 상태 표시용). 사용자와 칸을 함께 가져온다. */
    @Query("select r from Rental r join fetch r.user join fetch r.umbrella where r.returnedAt is null")
    List<Rental> findAllActiveWithUserAndUmbrella();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Rental r where r.id = :id")
    Optional<Rental> findByIdForUpdate(Long id);
}
