package com.example.teampass.dto;

import com.example.teampass.model.license.LicenseRequestStatus;

import java.time.LocalDateTime;

public record LicenseRequestFilter(
        Long userId,
        Long departmentId,
        Long productId,
        LicenseRequestStatus status,
        Long reviewedById,
        LocalDateTime createdAfter,
        LocalDateTime createdBefore
) {
    public LicenseRequestFilter {
        if (createdBefore != null && createdAfter != null && createdBefore.isBefore(createdAfter)) {
            throw new IllegalArgumentException(
                    "Parameter 'createdBefore' (" + createdBefore +
                            ") can not be before 'createdAfter' (" + createdAfter + ")"
            );
        }
    }
}
