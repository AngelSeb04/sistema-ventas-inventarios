package com.angelseb.ventasinventarios.inventory.repository;

import com.angelseb.ventasinventarios.inventory.entity.InventoryMovement;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InventoryMovementRepository extends JpaRepository<InventoryMovement, Long> {
}
