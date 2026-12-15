package com.example.rentrella.device.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "device_commands")
@Getter
@NoArgsConstructor
public class DeviceCommand {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long deviceId;

    /**
     * {@link CommandType} 이름. enum으로 매핑하면 MySQL ENUM이나 CHECK 제약이 생겨
     * 종류를 추가할 때 기존 DB에 저장할 수 없으므로 문자열로 저장한다.
     */
    @Column(length = 20)
    private String type;

    @Enumerated(EnumType.STRING)
    private CommandStatus status;

    /** 기기에 전달할 수 있는 시각. null이면 바로 전달한다. */
    private LocalDateTime availableAt;

    @Column(insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(insertable = false, updatable = false)
    private LocalDateTime updatedAt;

    public DeviceCommand(Long deviceId, CommandStatus status) {
        this(deviceId, CommandType.RENT, status);
    }

    public DeviceCommand(Long deviceId, CommandType type, CommandStatus status) {
        this.deviceId = deviceId;
        this.type = type.name();
        this.status = status;
    }

    /** 지정한 시각이 되면 기기에 전달되는 닫기 명령을 만든다. */
    public static DeviceCommand closeAt(Long deviceId, LocalDateTime availableAt) {
        DeviceCommand command = new DeviceCommand(deviceId, CommandType.CLOSE, CommandStatus.PENDING);
        command.availableAt = availableAt;
        return command;
    }

    public CommandType getType() {
        return type == null ? null : CommandType.valueOf(type);
    }

    public void complete() {
        this.status = CommandStatus.DONE;
    }

    public void cancel() {
        this.status = CommandStatus.CANCELLED;
    }
}
