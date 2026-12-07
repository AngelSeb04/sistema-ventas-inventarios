package com.angelseb.ventasinventarios.sales.dto;

import com.angelseb.ventasinventarios.sales.entity.Sale;

import java.time.Instant;

public record SaleSummary(Long id, Instant soldAt, SaleResponse.Seller seller, long totalUnits, String totalAmount) {

    public static SaleSummary from(Sale sale, long totalUnits) {
        var seller = sale.getUser();
        return new SaleSummary(sale.getId(), sale.getSoldAt(), new SaleResponse.Seller(seller.getId(), seller.getUsername()),
                totalUnits, sale.getTotalAmount().toPlainString());
    }
}
