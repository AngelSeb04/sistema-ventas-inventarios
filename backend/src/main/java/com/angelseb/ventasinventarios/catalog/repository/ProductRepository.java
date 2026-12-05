package com.angelseb.ventasinventarios.catalog.repository;

import com.angelseb.ventasinventarios.catalog.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long> {
}
