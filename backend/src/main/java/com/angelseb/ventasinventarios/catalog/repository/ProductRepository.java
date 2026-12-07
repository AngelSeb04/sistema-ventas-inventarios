package com.angelseb.ventasinventarios.catalog.repository;

import com.angelseb.ventasinventarios.catalog.entity.Product;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    @EntityGraph(attributePaths = "category")
    @Query("""
            select p from Product p join p.category c
            where (:visibleOnly = false or (p.active = true and c.active = true))
              and (:active is null or p.active = :active)
              and (:categoryId is null or c.id = :categoryId)
              and (:lowStock = false or (p.active = true and c.active = true and p.stockQuantity <= p.minimumStock))
              and (locate(lower(:term), lower(p.name)) > 0 or locate(lower(:term), lower(p.sku)) > 0)
            """)
    Page<Product> search(String term, Long categoryId, Boolean active, boolean lowStock, boolean visibleOnly,
                         Pageable pageable);

    @EntityGraph(attributePaths = "category")
    @Query("""
            select p from Product p join p.category c
            where p.id = :id and (:visibleOnly = false or (p.active = true and c.active = true))
            """)
    Optional<Product> findVisibleById(Long id, boolean visibleOnly);

    boolean existsByCategoryIdAndActiveTrue(Long categoryId);

    @Query(value = """
            select count(*) as "activeProducts",
                count(*) filter (where p.stock_quantity <= p.minimum_stock) as "lowStockProducts"
            from products p join categories c on c.id = p.category_id
            where p.active and c.active
            """, nativeQuery = true)
    ActiveStockCounts countActiveStock();

    interface ActiveStockCounts {
        long getActiveProducts();
        long getLowStockProducts();
    }

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :id")
    Optional<Product> lockById(Long id);
}
