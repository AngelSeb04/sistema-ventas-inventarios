package com.angelseb.ventasinventarios.sales.service;

import com.angelseb.ventasinventarios.common.error.ApiException;
import com.angelseb.ventasinventarios.common.time.BusinessDates;
import com.angelseb.ventasinventarios.common.web.PageResponse;
import com.angelseb.ventasinventarios.sales.dto.SaleResponse;
import com.angelseb.ventasinventarios.sales.dto.SaleSummary;
import com.angelseb.ventasinventarios.sales.entity.Sale;
import com.angelseb.ventasinventarios.sales.repository.SaleItemRepository;
import com.angelseb.ventasinventarios.sales.repository.SaleRepository;
import com.angelseb.ventasinventarios.security.AuthenticatedUser;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class SaleHistoryService {

    private static final Set<String> SORT_FIELDS = Set.of("id", "soldAt", "totalAmount");
    private static final PageRequest RECENT = PageRequest.of(0, 5, Sort.by(Sort.Direction.DESC, "soldAt", "id"));

    private final SaleRepository sales;
    private final SaleItemRepository items;

    public SaleHistoryService(SaleRepository sales, SaleItemRepository items) {
        this.sales = sales;
        this.items = items;
    }

    public PageResponse<SaleSummary> list(AuthenticatedUser actor, Long id, Long sellerId, LocalDate from, LocalDate to,
            int page, int size, String sort) {
        Long scopedSeller = SalesScope.sellerId(actor);
        if (scopedSeller != null && sellerId != null) {
            throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Solo ADMIN puede filtrar por vendedor.");
        }
        var range = BusinessDates.inclusiveRange(from, to);
        var pageable = PageResponse.request(page, size, sort, SORT_FIELDS);
        var dateOrder = pageable.getSort().getOrderFor("soldAt");
        if (dateOrder != null) {
            pageable = PageRequest.of(page, size, Sort.by(dateOrder, new Sort.Order(dateOrder.getDirection(), "id")));
        }
        var results = sales.search(id, scopedSeller == null ? sellerId : scopedSeller, range.start(), range.endExclusive(), pageable);
        return new PageResponse<>(summaries(results.getContent()), page, size, results.getTotalElements());
    }

    public SaleResponse detail(AuthenticatedUser actor, Long id) {
        var sale = sales.findVisibleById(id, SalesScope.sellerId(actor)).orElseThrow(() ->
                new ApiException(HttpStatus.NOT_FOUND, "SALE_NOT_FOUND", "No se encontró la venta."));
        return SaleResponse.from(sale, items.findAllBySaleIdOrderByProductIdAsc(id));
    }

    public List<SaleSummary> recent(AuthenticatedUser actor) {
        return summaries(sales.findRecent(SalesScope.sellerId(actor), RECENT));
    }

    private List<SaleSummary> summaries(List<Sale> sales) {
        if (sales.isEmpty()) {
            return List.of();
        }
        Map<Long, Long> units = items.unitsBySaleIds(sales.stream().map(Sale::getId).toList()).stream()
                .collect(Collectors.toMap(SaleItemRepository.SaleUnits::getSaleId, SaleItemRepository.SaleUnits::getUnits));
        return sales.stream().map(sale -> SaleSummary.from(sale, units.getOrDefault(sale.getId(), 0L))).toList();
    }
}
