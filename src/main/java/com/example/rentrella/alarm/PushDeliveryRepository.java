package com.example.rentrella.alarm;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PushDeliveryRepository extends JpaRepository<PushDelivery, Long> {
    List<PushDelivery> findTop100ByStatusAndAttemptsLessThanOrderByIdAsc(PushDeliveryStatus status, int attempts);
}
