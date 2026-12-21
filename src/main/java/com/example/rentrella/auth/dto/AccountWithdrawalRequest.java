package com.example.rentrella.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record AccountWithdrawalRequest(@NotBlank String password) {
}
