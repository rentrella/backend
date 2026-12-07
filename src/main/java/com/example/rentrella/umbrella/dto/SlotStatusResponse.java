package com.example.rentrella.umbrella.dto;

import com.example.rentrella.umbrella.entity.UmbrellaStatus;

public record SlotStatusResponse(Long deviceId, UmbrellaStatus status) {}
