package com.example.teampass.repository;

import java.util.List;

public interface CustomFilterRepository<E, F> {
    List<E> findByFilter(F filter);
}
