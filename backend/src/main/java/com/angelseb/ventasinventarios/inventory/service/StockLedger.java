package com.angelseb.ventasinventarios.inventory.service;

import com.angelseb.ventasinventarios.catalog.entity.Product;
import com.angelseb.ventasinventarios.catalog.repository.ProductRepository;
import com.angelseb.ventasinventarios.common.error.ApiException;
import com.angelseb.ventasinventarios.common.persistence.PostgresLockTimeout;
import com.angelseb.ventasinventarios.inventory.entity.InventoryMovement;
import com.angelseb.ventasinventarios.inventory.repository.InventoryMovementRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(propagation = Propagation.MANDATORY)
public class StockLedger {

    private final ProductRepository products;
    private final InventoryMovementRepository movements;
    private final PostgresLockTimeout lockTimeout;
    private final long lockTimeoutMs;

    public StockLedger(ProductRepository products, InventoryMovementRepository movements, PostgresLockTimeout lockTimeout,
            @Value("${INVENTORY_LOCK_TIMEOUT_MS:5000}") long lockTimeoutMs) {
        this.products = products;
        this.movements = movements;
        this.lockTimeout = lockTimeout;
        this.lockTimeoutMs = lockTimeoutMs;
    }

    public Product lockProduct(Long id) {
        lockTimeout.apply(lockTimeoutMs);
        return products.lockById(id).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND", "No se encontró el producto."));
    }

    /**
     * The caller must lock the movement's product before evaluating the operation.
     * The balance and the history participate in the caller's transaction.
     */
    public InventoryMovement record(InventoryMovement movement) {
        var product = movement.getProduct();
        long next = (long) product.getStockQuantity() + movement.getQuantityDelta();
        if (next < 0) {
            throw new ApiException(HttpStatus.CONFLICT, "INSUFFICIENT_STOCK", "La operación dejaría el stock por debajo de cero.");
        }
        if (next > Integer.MAX_VALUE) {
            throw new ApiException(HttpStatus.CONFLICT, "STOCK_OVERFLOW", "El saldo supera la capacidad de stock.");
        }
        product.setStockQuantity((int) next);
        return movements.save(movement);
    }
}
