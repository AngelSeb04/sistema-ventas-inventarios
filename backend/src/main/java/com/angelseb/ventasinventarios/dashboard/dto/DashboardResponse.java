package com.angelseb.ventasinventarios.dashboard.dto;

import java.time.LocalDate;

public final class DashboardResponse {

    private DashboardResponse() {
    }

    public record Summary(LocalDate date, String totalAmount, long saleCount, long activeProducts, long lowStockProducts) {
    }

    public record DailySales(LocalDate date, String totalAmount) {
    }
}
