package com.angelseb.ventasinventarios.sales.controller;

import com.angelseb.ventasinventarios.common.web.PageResponse;
import com.angelseb.ventasinventarios.sales.dto.SaleRequest;
import com.angelseb.ventasinventarios.sales.dto.SaleResponse;
import com.angelseb.ventasinventarios.sales.dto.SaleSummary;
import com.angelseb.ventasinventarios.sales.service.SaleHistoryService;
import com.angelseb.ventasinventarios.sales.service.SaleService;
import com.angelseb.ventasinventarios.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/sales")
@Tag(name = "Ventas")
class SaleController {

    private final SaleService sales;
    private final SaleHistoryService history;

    SaleController(SaleService sales, SaleHistoryService history) {
        this.sales = sales;
        this.history = history;
    }

    @GetMapping
    PageResponse<SaleSummary> list(@AuthenticationPrincipal AuthenticatedUser actor,
            @RequestParam(required = false) @Positive Long id,
            @RequestParam(required = false) @Positive Long sellerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(defaultValue = "soldAt,desc") @Size(max = 40) String sort) {
        return history.list(actor, id, sellerId, from, to, page, size, sort);
    }

    @GetMapping("/{id}")
    SaleResponse detail(@AuthenticationPrincipal AuthenticatedUser actor, @PathVariable @Positive Long id) {
        return history.detail(actor, id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    SaleResponse register(@AuthenticationPrincipal AuthenticatedUser actor, @Valid @RequestBody SaleRequest request) {
        return sales.register(actor.id(), request);
    }
}
