package com.angelseb.ventasinventarios.dashboard.service;

import com.angelseb.ventasinventarios.catalog.repository.ProductRepository;
import com.angelseb.ventasinventarios.common.time.BusinessDates;
import com.angelseb.ventasinventarios.dashboard.dto.DashboardResponse.DailySales;
import com.angelseb.ventasinventarios.dashboard.dto.DashboardResponse.Summary;
import com.angelseb.ventasinventarios.sales.dto.SaleSummary;
import com.angelseb.ventasinventarios.sales.repository.SaleRepository;
import com.angelseb.ventasinventarios.sales.service.SaleHistoryService;
import com.angelseb.ventasinventarios.sales.service.SalesScope;
import com.angelseb.ventasinventarios.security.AuthenticatedUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class DashboardService {

    private final SaleRepository sales;
    private final ProductRepository products;
    private final SaleHistoryService history;

    public DashboardService(SaleRepository sales, ProductRepository products, SaleHistoryService history) {
        this.sales = sales;
        this.products = products;
        this.history = history;
    }

    public Summary summary(AuthenticatedUser actor) {
        LocalDate today = LocalDate.now(BusinessDates.ZONE);
        var range = BusinessDates.inclusiveRange(today, today);
        var totals = sales.totals(SalesScope.sellerId(actor), range.start(), range.endExclusive());
        var stock = products.countActiveStock();
        return new Summary(today, money(totals.getTotalAmount()), totals.getSaleCount(),
                stock.getActiveProducts(), stock.getLowStockProducts());
    }

    public List<DailySales> trend(AuthenticatedUser actor) {
        LocalDate today = LocalDate.now(BusinessDates.ZONE);
        LocalDate first = today.minusDays(6);
        var range = BusinessDates.inclusiveRange(first, today);
        var amounts = sales.dailyAmounts(SalesScope.sellerId(actor), range.start(), range.endExclusive(), BusinessDates.ZONE_ID)
                .stream().collect(Collectors.toMap(SaleRepository.DailyAmount::getDay, SaleRepository.DailyAmount::getTotalAmount));
        return first.datesUntil(today.plusDays(1)).map(day -> new DailySales(day, money(amounts.get(day)))).toList();
    }

    public List<SaleSummary> recent(AuthenticatedUser actor) {
        return history.recent(actor);
    }

    private static String money(BigDecimal amount) {
        return (amount == null ? BigDecimal.ZERO : amount).setScale(2).toPlainString();
    }
}
