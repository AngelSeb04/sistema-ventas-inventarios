package com.angelseb.ventasinventarios.sales.repository;

import com.angelseb.ventasinventarios.sales.entity.Sale;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface SaleRepository extends JpaRepository<Sale, Long> {

    @EntityGraph(attributePaths = "user")
    @Query("""
            select sale from Sale sale where (:id is null or sale.id = :id)
                and (:sellerId is null or sale.user.id = :sellerId)
                and (cast(:startTime as Instant) is null or sale.soldAt >= :startTime)
                and (cast(:endTime as Instant) is null or sale.soldAt < :endTime)
            """)
    Page<Sale> search(Long id, Long sellerId, Instant startTime, Instant endTime, Pageable pageable);

    @EntityGraph(attributePaths = "user")
    @Query("select sale from Sale sale where sale.id = :id and (:sellerId is null or sale.user.id = :sellerId)")
    Optional<Sale> findVisibleById(Long id, Long sellerId);

    @EntityGraph(attributePaths = "user")
    @Query("select sale from Sale sale where (:sellerId is null or sale.user.id = :sellerId)")
    List<Sale> findRecent(Long sellerId, Pageable pageable);

    @Query("""
            select count(sale) as saleCount, sum(sale.totalAmount) as totalAmount from Sale sale
                where sale.soldAt >= :startTime and sale.soldAt < :endTime
                and (:sellerId is null or sale.user.id = :sellerId)
            """)
    Totals totals(Long sellerId, Instant startTime, Instant endTime);

    @Query(value = """
            select cast(timezone(:zone, sold_at) as date) as day, sum(total_amount) as "totalAmount"
            from sales
            where sold_at >= :startTime and sold_at < :endTime
                and (cast(:sellerId as bigint) is null or user_id = :sellerId)
            group by 1
            """, nativeQuery = true)
    List<DailyAmount> dailyAmounts(Long sellerId, Instant startTime, Instant endTime, String zone);

    interface Totals {
        long getSaleCount();
        BigDecimal getTotalAmount();
    }

    interface DailyAmount {
        LocalDate getDay();
        BigDecimal getTotalAmount();
    }
}
