package com.example.teampass.dto;

import com.example.teampass.model.license.LicenseStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record LicenseFilter(
        Long ownerId,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        LocalDateTime assignedBefore,
        LocalDateTime assignedAfter,
        LocalDateTime releasedBefore,
        LocalDateTime releasedAfter,
        Long productId,
        LicenseStatus status
) {
    public LicenseFilter {
        if (assignedBefore != null && assignedAfter != null && assignedBefore.isBefore(assignedAfter)) {
            throw new IllegalArgumentException(
                    "Parameter 'assignedBefore' (" + assignedBefore +
                    ") can not be before 'assignedAfter' (" + assignedAfter + ")"
            );
        }
        if (releasedBefore != null && releasedAfter != null && releasedBefore.isBefore(releasedAfter)) {
            throw new IllegalArgumentException(
                    "Parameter 'releasedBefore' (" + releasedBefore +
                    ") can not be before 'releasedAfter' (" + releasedAfter + ")"
            );
        }
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new IllegalArgumentException(
                    "Parameter 'minPrice' (" + minPrice +
                    ") can not be greater than 'maxPrice' (" + maxPrice + ")"
            );
        }
    }
}
