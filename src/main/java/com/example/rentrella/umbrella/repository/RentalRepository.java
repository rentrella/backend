package com.example.rentrella.umbrella.repository;

import com.example.rentrella.umbrella.entity.Rental;
import com.example.rentrella.umbrella.entity.Umbrella;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface RentalRepository extends JpaRepository<Rental, Long> {
    Optional<Rental> findByUserIdAndReturnedAtIsNull(Long userId);
    boolean existsByUserIdAndReturnedAtIsNull(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Rental> findByUmbrellaAndReturnedAtIsNull(Umbrella umbrella);

    List<Rental> findByReturnedAtIsNullAndRentedAtBefore(LocalDateTime cutoff);
    List<Rental> findAllByOrderByRentedAtDesc();
    long countByUserId(Long userId);

    interface ActiveSlotRental {
        Long getDeviceId();
        Long getUserId();
        LocalDateTime getRentedAt();
    }

    @Query("""
            select r.umbrella.deviceId as deviceId, r.user.id as userId, r.rentedAt as rentedAt
            from Rental r
            where r.returnedAt is null
            order by r.rentedAt desc, r.id desc
            """)
    List<ActiveSlotRental> findActiveSlotRentals();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Rental r where r.id = :id")
    Optional<Rental> findByIdForUpdate(Long id);
}
