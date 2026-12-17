package com.example.teampass.repository;

import com.example.teampass.dto.ProductFilter;
import com.example.teampass.model.product.Product;

public interface ProductRepositoryCustom extends CustomFilterRepository<Product, ProductFilter> {
}