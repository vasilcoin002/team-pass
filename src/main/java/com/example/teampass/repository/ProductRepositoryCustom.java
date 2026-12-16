package com.example.teampass.repository;

import com.example.teampass.dto.ProductFilter;
import com.example.teampass.model.product.Product;

import java.util.List;

public interface ProductRepositoryCustom {
    List<Product> findByFilter(ProductFilter filter);
}
