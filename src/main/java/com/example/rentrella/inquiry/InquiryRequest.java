package com.example.rentrella.inquiry;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record InquiryRequest(@NotBlank @Size(max = 2000) String content) {}
