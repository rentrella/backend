package com.example.rentrella.device.dto;

import com.example.rentrella.device.entity.DeviceCommand;

public record PollResponse(boolean hasCommand, Long commandId, String type) {

    public static PollResponse none() {
        return new PollResponse(false, null, null);
    }

    public static PollResponse of(DeviceCommand command) {
        return new PollResponse(true, command.getId(),
                command.getType() == null ? "RENT" : command.getType().name());
    }
}
