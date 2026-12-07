package com.angelseb.ventasinventarios.dashboard.controller;

import com.angelseb.ventasinventarios.dashboard.dto.DashboardResponse.DailySales;
import com.angelseb.ventasinventarios.dashboard.dto.DashboardResponse.Summary;
import com.angelseb.ventasinventarios.dashboard.service.DashboardService;
import com.angelseb.ventasinventarios.sales.dto.SaleSummary;
import com.angelseb.ventasinventarios.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/dashboard")
@Tag(name = "Dashboard")
class DashboardController {

    private final DashboardService dashboard;

    DashboardController(DashboardService dashboard) {
        this.dashboard = dashboard;
    }

    @GetMapping("/summary")
    Summary summary(@AuthenticationPrincipal AuthenticatedUser actor) {
        return dashboard.summary(actor);
    }

    @GetMapping("/sales-trend")
    List<DailySales> trend(@AuthenticationPrincipal AuthenticatedUser actor) {
        return dashboard.trend(actor);
    }

    @GetMapping("/recent-sales")
    List<SaleSummary> recent(@AuthenticationPrincipal AuthenticatedUser actor) {
        return dashboard.recent(actor);
    }
}
