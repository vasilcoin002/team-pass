package com.example.teampass.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import lombok.NonNull;

import java.util.ArrayList;
import java.util.List;

public abstract class AbstractCriteriaRepository<E, F> {

    @PersistenceContext
    protected EntityManager em;

    private final Class<E> entityClass;

    protected AbstractCriteriaRepository(Class<E> entityClass) {
        this.entityClass = entityClass;
    }

    public List<E> findByFilter(F filter) {
        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<E> cq = cb.createQuery(entityClass);
        Root<E> root = cq.from(entityClass);

        List<Predicate> predicates = new ArrayList<>();
        if (filter != null) {
            configureQuery(filter, cb, cq, root, predicates);
        }

        cq.where(predicates.toArray(new Predicate[0]));
        return em.createQuery(cq).getResultList();
    }

    protected abstract void configureQuery(
            @NonNull F filter,
            @NonNull CriteriaBuilder cb,
            @NonNull CriteriaQuery<E> cq,
            @NonNull Root<E> root,
            @NonNull List<Predicate> predicates
    );
}
