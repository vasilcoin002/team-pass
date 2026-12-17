package com.example.teampass.dto;

import com.example.teampass.model.product.Category;
import com.example.teampass.model.product.Price;
import jakarta.validation.constraints.PositiveOrZero;

import java.util.Set;

public record UpdateProductRequest (

    String name,
    String description,
    @PositiveOrZero Integer maxSeatsCount,
    Price price,
    Set<Category> categories

) {
    public boolean isEmpty() {
        return name == null &&
                description == null &&
                maxSeatsCount == null &&
                price == null &&
                categories == null;
    }
}
