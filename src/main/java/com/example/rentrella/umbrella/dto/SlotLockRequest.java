package com.example.rentrella.umbrella.dto;

import com.example.rentrella.umbrella.entity.LockReason;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SlotLockRequest(@NotNull LockReason reason, @Size(max = 255) String note) {}
