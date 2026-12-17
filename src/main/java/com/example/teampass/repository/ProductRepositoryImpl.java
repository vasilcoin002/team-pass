package com.example.teampass.repository;

import com.example.teampass.dto.ProductFilter;
import com.example.teampass.model.license.License;
import com.example.teampass.model.license.LicenseStatus;
import com.example.teampass.model.product.Category;
import com.example.teampass.model.product.Product;
import jakarta.persistence.criteria.*;
import lombok.NonNull;

import java.util.List;

public class ProductRepositoryImpl extends AbstractCriteriaRepository<Product, ProductFilter> implements ProductRepositoryCustom {

    protected ProductRepositoryImpl() {
        super(Product.class);
    }

    @Override
    protected void configureQuery(
            @NonNull ProductFilter filter,
            @NonNull CriteriaBuilder cb,
            @NonNull CriteriaQuery<Product> cq,
            @NonNull Root<Product> root,
            @NonNull List<Predicate> predicates
    ) {
        if (filter.name() != null && !filter.name().isBlank()) {
            predicates.add(cb.like(
                    cb.lower(root.get("name")),
                    "%" + filter.name().toLowerCase() + "%"
            ));
        }
        if (filter.currency() != null) {
            predicates.add(cb.equal(root.get("price").get("currency"), filter.currency()));
        }
        if (filter.minPrice() != null) {
            predicates.add(cb.greaterThanOrEqualTo(root.get("price").get("amount"), filter.minPrice()));
        }
        if (filter.maxPrice() != null) {
            predicates.add(cb.lessThanOrEqualTo(root.get("price").get("amount"), filter.maxPrice()));
        }
        if (filter.categoryId() != null) {
            Join<Product, Category> categoryJoin = root.join("categories");
            predicates.add(cb.equal(categoryJoin.get("id"), filter.categoryId()));
            cq.distinct(true);
        }
        if (filter.active() != null) {
            predicates.add(cb.equal(root.get("active"), filter.active()));
        }
        if (Boolean.TRUE.equals(filter.onlyWithAvailableSeats())) {
            Subquery<Long> activeCountSubquery = cq.subquery(Long.class);
            Root<License> licenseRoot = activeCountSubquery.from(License.class);
            activeCountSubquery.select(cb.count(licenseRoot))
                    .where(
                            cb.equal(licenseRoot.get("product"), root),
                            cb.equal(licenseRoot.get("status"), LicenseStatus.ACTIVE)
                    );

            predicates.add(cb.or(
                    cb.isNull(root.get("maxSeatsCount")),
                    cb.lessThan(activeCountSubquery, root.get("maxSeatsCount").as(Long.class))
            ));
        }
    }
}
