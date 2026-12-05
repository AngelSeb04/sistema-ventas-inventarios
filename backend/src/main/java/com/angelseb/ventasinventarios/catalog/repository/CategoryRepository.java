package com.angelseb.ventasinventarios.catalog.repository;

import com.angelseb.ventasinventarios.catalog.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, Long> {
}
