package com.example.rentrella.umbrella.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record LossReportRequest(@NotNull @Positive Long rentalId,
                                @NotBlank @Size(max = 1000) String description) {}
