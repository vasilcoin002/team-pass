package com.example.teampass.dto;

import com.example.teampass.model.product.Currency;

import java.math.BigDecimal;

public record ProductFilter(
        String name,
        Currency currency,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        Boolean active,
        Long categoryId,
        Boolean onlyWithAvailableSeats
) {
}
