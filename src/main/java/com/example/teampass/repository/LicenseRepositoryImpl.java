package com.example.teampass.repository;

import com.example.teampass.dto.LicenseFilter;
import com.example.teampass.model.license.License;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import lombok.NonNull;

import java.util.List;

public class LicenseRepositoryImpl extends AbstractCriteriaRepository<License, LicenseFilter> implements LicenseRepositoryCustom {

    protected LicenseRepositoryImpl() {
        super(License.class);
    }

    @Override
    protected void configureQuery(
            @NonNull LicenseFilter filter,
            @NonNull CriteriaBuilder cb,
            @NonNull CriteriaQuery<License> cq,
            @NonNull Root<License> root,
            @NonNull List<Predicate> predicates
    ) {
        if (filter.ownerId() != null) {
            predicates.add(
                    cb.equal(root.get("user").get("id"), filter.ownerId())
            );
        }
        if (filter.minPrice() != null) {
            predicates.add(
                    cb.greaterThanOrEqualTo(root.get("lockedPrice"), filter.minPrice())
            );
        }
        if (filter.maxPrice() != null) {
            predicates.add(
                    cb.lessThanOrEqualTo(root.get("lockedPrice"), filter.maxPrice())
            );
        }
        if (filter.assignedAfter() != null) {
            predicates.add(
                    cb.greaterThanOrEqualTo(root.get("assignedAt"), filter.assignedAfter())
            );
        }
        if (filter.assignedBefore() != null) {
            predicates.add(
                    cb.lessThanOrEqualTo(root.get("assignedAt"), filter.assignedBefore())
            );
        }
        if (filter.releasedAfter() != null) {
            predicates.add(
                    cb.greaterThanOrEqualTo(root.get("releasedAt"), filter.releasedAfter())
            );
        }
        if (filter.releasedBefore() != null) {
            predicates.add(
                    cb.lessThanOrEqualTo(root.get("releasedAt"), filter.releasedBefore())
            );
        }
        if (filter.productId() != null) {
            predicates.add(
                    cb.equal(root.get("product").get("id"), filter.productId())
            );
        }
        if (filter.status() != null) {
            predicates.add(
                    cb.equal(root.get("status"), filter.status())
            );
        }
    }

}
