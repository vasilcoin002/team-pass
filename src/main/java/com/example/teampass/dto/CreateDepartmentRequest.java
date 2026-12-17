package com.example.teampass.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

public record CreateDepartmentRequest(

        @NotBlank String name,
        @NotNull @PositiveOrZero BigDecimal defaultMonthlyLimit

) {}
