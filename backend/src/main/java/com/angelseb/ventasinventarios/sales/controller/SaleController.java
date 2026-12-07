package com.angelseb.ventasinventarios.sales.controller;

import com.angelseb.ventasinventarios.sales.dto.SaleRequest;
import com.angelseb.ventasinventarios.sales.dto.SaleResponse;
import com.angelseb.ventasinventarios.sales.service.SaleService;
import com.angelseb.ventasinventarios.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sales")
@Tag(name = "Ventas")
class SaleController {

    private final SaleService sales;

    SaleController(SaleService sales) {
        this.sales = sales;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    SaleResponse register(@AuthenticationPrincipal AuthenticatedUser actor, @Valid @RequestBody SaleRequest request) {
        return sales.register(actor.id(), request);
    }
}
