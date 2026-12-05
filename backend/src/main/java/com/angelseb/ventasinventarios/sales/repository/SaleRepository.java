package com.angelseb.ventasinventarios.sales.repository;

import com.angelseb.ventasinventarios.sales.entity.Sale;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SaleRepository extends JpaRepository<Sale, Long> {
}
