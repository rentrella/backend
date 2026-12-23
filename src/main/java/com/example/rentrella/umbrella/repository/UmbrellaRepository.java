package com.example.rentrella.umbrella.repository;

import com.example.rentrella.umbrella.entity.Umbrella;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;

import java.util.Optional;

public interface UmbrellaRepository extends JpaRepository<Umbrella, Long> {

    Optional<Umbrella> findByDeviceId(Long deviceId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Umbrella u where u.deviceId = :deviceId")
    Optional<Umbrella> findByDeviceIdForUpdate(Long deviceId);

    /** 지정 상태이면서 관리자가 관리 중이 아닌 칸의 수 */
    long countByStatusAndManagedFalse(com.example.rentrella.umbrella.entity.UmbrellaStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Umbrella u")
    java.util.List<Umbrella> findAllForUpdate();
}
