package com.angelseb.ventasinventarios.inventory.dto;

import com.angelseb.ventasinventarios.inventory.entity.InventoryMovement;
import com.angelseb.ventasinventarios.inventory.entity.MovementType;

import java.time.Instant;

public record MovementResponse(Long id, Long productId, String sku, String productName, Long userId, String username,
                               MovementType type, int quantityDelta, Instant occurredAt, String reason, Long saleItemId) {

    public static MovementResponse from(InventoryMovement movement) {
        var product = movement.getProduct();
        var user = movement.getUser();
        var saleItem = movement.getSaleItem();
        return new MovementResponse(movement.getId(), product.getId(), product.getSku(), product.getName(),
                user.getId(), user.getUsername(), movement.getType(), movement.getQuantityDelta(), movement.getOccurredAt(),
                movement.getReason(), saleItem == null ? null : saleItem.getId());
    }
}
