package com.example.teampass.repository;

import java.util.List;

public interface CustomFilterRepository<T, F> {
    List<T> findByFilter(F filter);
}
