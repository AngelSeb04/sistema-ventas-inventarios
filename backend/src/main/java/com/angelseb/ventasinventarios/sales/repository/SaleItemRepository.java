package com.angelseb.ventasinventarios.sales.repository;

import com.angelseb.ventasinventarios.sales.entity.SaleItem;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SaleItemRepository extends JpaRepository<SaleItem, Long> {
}
