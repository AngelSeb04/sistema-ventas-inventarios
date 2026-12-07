package com.angelseb.ventasinventarios.inventory.controller;

import com.angelseb.ventasinventarios.catalog.dto.ProductResponse;
import com.angelseb.ventasinventarios.catalog.service.CatalogService;
import com.angelseb.ventasinventarios.common.web.PageResponse;
import com.angelseb.ventasinventarios.inventory.dto.InventoryRequests.Adjustment;
import com.angelseb.ventasinventarios.inventory.dto.InventoryRequests.Entry;
import com.angelseb.ventasinventarios.inventory.dto.MovementResponse;
import com.angelseb.ventasinventarios.inventory.entity.MovementType;
import com.angelseb.ventasinventarios.inventory.service.InventoryService;
import com.angelseb.ventasinventarios.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.time.LocalDate;

@RestController
@RequestMapping("/api/inventory")
@Tag(name = "Inventario")
class InventoryController {

    private final CatalogService catalog;
    private final InventoryService inventory;

    InventoryController(CatalogService catalog, InventoryService inventory) {
        this.catalog = catalog;
        this.inventory = inventory;
    }

    @GetMapping("/stock")
    PageResponse<ProductResponse> stock(@RequestParam(defaultValue = "") @Size(max = 150) String search,
            @RequestParam(required = false) @Positive Long categoryId, @RequestParam(required = false) Boolean active,
            @RequestParam(defaultValue = "false") boolean lowStock, @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(defaultValue = "id,asc") @Size(max = 40) String sort) {
        return catalog.listProducts(search, categoryId, active, lowStock, false, page, size, sort);
    }

    @GetMapping("/movements")
    PageResponse<MovementResponse> list(@RequestParam(required = false) @Positive Long productId,
            @RequestParam(required = false) MovementType type, @RequestParam(required = false) @Positive Long userId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") @Min(0) int page, @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(defaultValue = "occurredAt,desc") @Size(max = 40) String sort) {
        return inventory.list(productId, type, userId, from, to, page, size, sort);
    }

    @GetMapping("/movements/{id}")
    MovementResponse get(@PathVariable @Positive Long id) {
        return inventory.get(id);
    }

    @PostMapping("/entries")
    ResponseEntity<MovementResponse> entry(@AuthenticationPrincipal AuthenticatedUser actor, @Valid @RequestBody Entry request) {
        return created(inventory.entry(actor.id(), request));
    }

    @PostMapping("/adjustments")
    ResponseEntity<MovementResponse> adjustment(@AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody Adjustment request) {
        return created(inventory.adjustment(actor.id(), request));
    }

    private static ResponseEntity<MovementResponse> created(MovementResponse movement) {
        return ResponseEntity.created(URI.create("/api/inventory/movements/" + movement.id())).body(movement);
    }
}
