package com.example.rentrella.profile;

import jakarta.validation.constraints.NotNull;

public record NotificationSettingRequest(@NotNull Boolean enabled) {}
