package com.example.teampass.dto;

import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

public record UpdateDepartmentRequest(

        String name,
        @PositiveOrZero BigDecimal defaultMonthlyLimit

) {
    public boolean isEmpty() {
        return name == null && defaultMonthlyLimit == null;
    }
}
