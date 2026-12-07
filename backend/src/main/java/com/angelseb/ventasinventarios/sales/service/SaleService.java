package com.angelseb.ventasinventarios.sales.service;

import com.angelseb.ventasinventarios.catalog.entity.Product;
import com.angelseb.ventasinventarios.common.error.ApiException;
import com.angelseb.ventasinventarios.inventory.entity.InventoryMovement;
import com.angelseb.ventasinventarios.inventory.entity.MovementType;
import com.angelseb.ventasinventarios.inventory.service.StockLedger;
import com.angelseb.ventasinventarios.sales.dto.SaleRequest;
import com.angelseb.ventasinventarios.sales.dto.SaleResponse;
import com.angelseb.ventasinventarios.sales.entity.Sale;
import com.angelseb.ventasinventarios.sales.entity.SaleItem;
import com.angelseb.ventasinventarios.sales.repository.SaleItemRepository;
import com.angelseb.ventasinventarios.sales.repository.SaleRepository;
import com.angelseb.ventasinventarios.users.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.TreeMap;

@Service
public class SaleService {

    private static final BigDecimal MAX_AMOUNT = new BigDecimal("99999999999999999.99");

    private final SaleRepository sales;
    private final SaleItemRepository saleItems;
    private final UserRepository users;
    private final StockLedger ledger;

    public SaleService(SaleRepository sales, SaleItemRepository saleItems, UserRepository users, StockLedger ledger) {
        this.sales = sales;
        this.saleItems = saleItems;
        this.users = users;
        this.ledger = ledger;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SaleResponse register(Long sellerId, SaleRequest request) {
        var quantities = new TreeMap<Long, Integer>();
        for (var item : request.items()) {
            Long id = item.productId().longValueExact();
            if (quantities.putIfAbsent(id, item.quantity().intValueExact()) != null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "DUPLICATE_PRODUCT", "Cada producto debe aparecer una sola vez en la venta.");
            }
        }

        var locked = new ArrayList<Product>(quantities.size());
        for (Long id : quantities.keySet()) {
            locked.add(ledger.lockProduct(id));
        }

        BigDecimal total = BigDecimal.ZERO.setScale(2);
        var pricedItems = new ArrayList<PricedItem>(locked.size());
        for (Product product : locked) {
            if (!product.isActive() || !product.getCategory().isActive()) {
                throw new ApiException(HttpStatus.CONFLICT, "INACTIVE_PRODUCT",
                        "El producto " + product.getSku() + " y su categoría deben estar activos.");
            }
            int quantity = quantities.get(product.getId());
            ledger.validateStockChange(product, -quantity);
            BigDecimal price = product.getUnitPrice();
            BigDecimal subtotal = price.multiply(BigDecimal.valueOf(quantity));
            total = total.add(subtotal);
            if (total.compareTo(MAX_AMOUNT) > 0) {
                throw new ApiException(HttpStatus.CONFLICT, "SALE_AMOUNT_OVERFLOW", "El importe supera la capacidad monetaria de la venta.");
            }
            pricedItems.add(new PricedItem(product, quantity, price, subtotal));
        }

        var seller = users.getReferenceById(sellerId);
        Instant soldAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
        var sale = sales.save(new Sale(seller, soldAt, total));
        var details = new ArrayList<SaleItem>(pricedItems.size());
        for (var row : pricedItems) {
            var detail = saleItems.save(new SaleItem(sale, row.product(), row.quantity(), row.price(), row.subtotal()));
            ledger.record(new InventoryMovement(row.product(), seller, detail, MovementType.SALE, -row.quantity(), soldAt, null));
            details.add(detail);
        }
        return SaleResponse.from(sale, details);
    }

    private record PricedItem(Product product, int quantity, BigDecimal price, BigDecimal subtotal) {
    }
}
