package com.example.rentrella.device.repository;

import com.example.rentrella.device.entity.CommandStatus;
import com.example.rentrella.device.entity.DeviceCommand;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.List;

public interface DeviceCommandRepository extends JpaRepository<DeviceCommand, Long> {

    /** 지금 기기에 전달할 수 있는 가장 오래된 대기 명령. 예약 시각이 안 된 명령은 제외한다. */
    @Query("""
            select c from DeviceCommand c
            where c.deviceId = :deviceId
              and c.status = com.example.rentrella.device.entity.CommandStatus.PENDING
              and (c.availableAt is null or c.availableAt <= :now)
            order by c.id asc
            limit 1
            """)
    Optional<DeviceCommand> findNextDeliverable(Long deviceId, LocalDateTime now);

    List<DeviceCommand> findAllByDeviceIdAndStatus(Long deviceId, CommandStatus status);

    /** 해당 칸에 아직 처리되지 않은 지정 종류의 명령이 있는지. type은 CommandType 이름 문자열. */
    boolean existsByDeviceIdAndStatusAndTypeIn(Long deviceId, CommandStatus status, java.util.Collection<String> types);

    /** 지정 상태·종류의 명령 전체를 오래된 순으로. 칸 목록에서 닫히는 중인 칸을 한 번에 찾을 때 쓴다. */
    List<DeviceCommand> findAllByStatusAndTypeOrderByIdAsc(CommandStatus status, String type);

    /** 지정 상태·종류들의 명령 전체. 칸 목록에서 열리는 중인 칸을 한 번에 찾을 때 쓴다. */
    List<DeviceCommand> findAllByStatusAndTypeIn(CommandStatus status, java.util.Collection<String> types);

    /** 해당 칸의 지정 상태·종류 명령 중 가장 오래된 것. type은 CommandType 이름 문자열. */
    Optional<DeviceCommand> findFirstByDeviceIdAndStatusAndTypeOrderByIdAsc(Long deviceId, CommandStatus status, String type);
}
