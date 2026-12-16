package com.example.teampass.repository;

import com.example.teampass.dto.ProductFilter;
import com.example.teampass.model.license.License;
import com.example.teampass.model.license.LicenseStatus;
import com.example.teampass.model.product.Category;
import com.example.teampass.model.product.Product;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.*;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;

@Repository
public class ProductRepositoryImpl implements ProductRepositoryCustom {
    @PersistenceContext private EntityManager em;

    @Override
    public List<Product> findByFilter(ProductFilter filter) {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Product> cq = cb.createQuery(Product.class);
        Root<Product> root = cq.from(Product.class);
        List<Predicate> predicates = new ArrayList<>();

        if (filter == null) {
            cq.where(predicates.toArray(new Predicate[0]));
            return em.createQuery(cq).getResultList();
        }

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

        cq.where(predicates.toArray(new Predicate[0]));
        return em.createQuery(cq).getResultList();
    }
}
