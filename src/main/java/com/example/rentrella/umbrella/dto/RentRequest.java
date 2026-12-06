package com.example.rentrella.umbrella.dto;

public record RentRequest(@jakarta.validation.constraints.NotNull @jakarta.validation.constraints.Positive Long deviceId) {
}
