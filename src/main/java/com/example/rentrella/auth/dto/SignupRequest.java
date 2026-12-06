package com.example.rentrella.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SignupRequest(
        @Email @NotBlank @jakarta.validation.constraints.Pattern(regexp = "s[0-9]+@gsm\\.hs\\.kr", message = "학교 이메일을 입력하세요.") String email,
        @NotBlank @Size(min = 6, max = 20) String password,
        @NotBlank @Size(max = 50) String name,
        @Size(max = 20) String studentNumber,
        @Size(max = 100) String dataGsmId,
        @NotBlank String verificationCode
) {
}
