package com.example.teampass.repository;

import com.example.teampass.dto.LicenseRequestFilter;
import com.example.teampass.model.license.LicenseRequest;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import lombok.NonNull;

import java.util.List;

public class LicenseRequestRepositoryImpl extends AbstractCriteriaRepository<LicenseRequest, LicenseRequestFilter> implements LicenseRequestRepositoryCustom{

    public LicenseRequestRepositoryImpl() {
        super(LicenseRequest.class);
    }

    @Override
    protected void configureQuery(
            @NonNull LicenseRequestFilter filter,
            @NonNull CriteriaBuilder cb,
            @NonNull CriteriaQuery<LicenseRequest> cq,
            @NonNull Root<LicenseRequest> root,
            @NonNull List<Predicate> predicates
    ) {
        if (filter.userId() != null) {
            predicates.add(
                    cb.equal(root.get("user").get("id"), filter.userId())
            );
        }
        if (filter.departmentId() != null) {
            predicates.add(
                    cb.equal(root.get("department").get("id"), filter.departmentId())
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
        if (filter.reviewedById() != null) {
            predicates.add(
                    cb.equal(root.get("reviewedBy").get("id"), filter.reviewedById())
            );
        }
        if (filter.createdAfter() != null) {
            predicates.add(
                    cb.greaterThanOrEqualTo(root.get("at"), filter.createdAfter())
            );
        }
        if (filter.createdBefore() != null) {
            predicates.add(
                    cb.lessThanOrEqualTo(root.get("at"), filter.createdBefore())
            );
        }
    }
}
