package com.angelseb.ventasinventarios.sales.repository;

import com.angelseb.ventasinventarios.sales.entity.SaleItem;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;

public interface SaleItemRepository extends JpaRepository<SaleItem, Long> {

    @EntityGraph(attributePaths = "product")
    List<SaleItem> findAllBySaleIdOrderByProductIdAsc(Long saleId);

    @Query("""
            select item.sale.id as saleId, sum(item.quantity) as units from SaleItem item
            where item.sale.id in :saleIds group by item.sale.id
            """)
    List<SaleUnits> unitsBySaleIds(Collection<Long> saleIds);

    interface SaleUnits {
        Long getSaleId();
        long getUnits();
    }
}
