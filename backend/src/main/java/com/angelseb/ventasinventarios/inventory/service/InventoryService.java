package com.angelseb.ventasinventarios.inventory.service;

import com.angelseb.ventasinventarios.common.error.ApiException;
import com.angelseb.ventasinventarios.common.web.PageResponse;
import com.angelseb.ventasinventarios.inventory.dto.InventoryRequests.Adjustment;
import com.angelseb.ventasinventarios.inventory.dto.InventoryRequests.Direction;
import com.angelseb.ventasinventarios.inventory.dto.InventoryRequests.Entry;
import com.angelseb.ventasinventarios.inventory.dto.MovementResponse;
import com.angelseb.ventasinventarios.inventory.entity.InventoryMovement;
import com.angelseb.ventasinventarios.inventory.entity.MovementType;
import com.angelseb.ventasinventarios.inventory.repository.InventoryMovementRepository;
import com.angelseb.ventasinventarios.users.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class InventoryService {

    private static final ZoneId INVENTORY_ZONE = ZoneId.of("America/Lima");
    private static final Set<String> MOVEMENT_SORT = Set.of("id", "occurredAt", "quantityDelta", "type");

    private final StockLedger ledger;
    private final InventoryMovementRepository movements;
    private final UserRepository users;

    public InventoryService(StockLedger ledger, InventoryMovementRepository movements, UserRepository users) {
        this.ledger = ledger;
        this.movements = movements;
        this.users = users;
    }

    public PageResponse<MovementResponse> list(Long productId, MovementType type, Long userId, LocalDate from,
            LocalDate to, int page, int size, String sort) {
        if ((from != null && (from.getYear() < 1 || from.getYear() > 9999))
                || (to != null && (to.getYear() < 1 || to.getYear() > 9999))
                || (from != null && to != null && from.isAfter(to))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_DATE_RANGE", "El intervalo de fechas no es válido.");
        }
        Instant start = from == null ? null : from.atStartOfDay(INVENTORY_ZONE).toInstant();
        Instant end = to == null ? null : to.plusDays(1).atStartOfDay(INVENTORY_ZONE).toInstant();
        return PageResponse.from(movements.search(productId, type, userId, start, end,
                PageResponse.request(page, size, sort, MOVEMENT_SORT)).map(MovementResponse::from));
    }

    public MovementResponse get(Long id) {
        return movements.findDetailedById(id).map(MovementResponse::from).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "MOVEMENT_NOT_FOUND", "No se encontró el movimiento."));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MovementResponse entry(Long actorId, Entry request) {
        return register(actorId, request.productId(), request.quantity().intValueExact(), MovementType.ENTRY, request.reason());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public MovementResponse adjustment(Long actorId, Adjustment request) {
        int quantity = request.quantity().intValueExact();
        int delta = request.direction() == Direction.INCREASE ? quantity : -quantity;
        return register(actorId, request.productId(), delta, MovementType.ADJUSTMENT, request.reason());
    }

    private MovementResponse register(Long actorId, Long productId, int delta, MovementType type, String reason) {
        var product = ledger.lockProduct(productId);
        if (type == MovementType.ENTRY && (!product.isActive() || !product.getCategory().isActive())) {
            throw new ApiException(HttpStatus.CONFLICT, "INACTIVE_PRODUCT", "La entrada requiere un producto y una categoría activos.");
        }
        // Corrections remain auditable even after the product or category has been deactivated.
        var movement = new InventoryMovement(product, users.getReferenceById(actorId), null, type, delta,
                Instant.now(), reason.strip());
        return MovementResponse.from(ledger.record(movement));
    }
}
