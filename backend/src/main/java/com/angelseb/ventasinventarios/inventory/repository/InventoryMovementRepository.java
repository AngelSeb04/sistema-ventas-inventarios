package com.angelseb.ventasinventarios.inventory.repository;

import com.angelseb.ventasinventarios.inventory.entity.InventoryMovement;
import com.angelseb.ventasinventarios.inventory.entity.MovementType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Optional;

public interface InventoryMovementRepository extends JpaRepository<InventoryMovement, Long> {

    @EntityGraph(attributePaths = {"product", "user"})
    @Query("""
            select movement from InventoryMovement movement
            where (:productId is null or movement.product.id = :productId)
              and (:type is null or movement.type = :type)
              and (:userId is null or movement.user.id = :userId)
              and (cast(:startTime as Instant) is null or movement.occurredAt >= :startTime)
              and (cast(:endTime as Instant) is null or movement.occurredAt < :endTime)
            """)
    Page<InventoryMovement> search(Long productId, MovementType type, Long userId, Instant startTime,
                                    Instant endTime, Pageable pageable);

    @EntityGraph(attributePaths = {"product", "user"})
    @Query("select movement from InventoryMovement movement where movement.id = :id")
    Optional<InventoryMovement> findDetailedById(Long id);
}
