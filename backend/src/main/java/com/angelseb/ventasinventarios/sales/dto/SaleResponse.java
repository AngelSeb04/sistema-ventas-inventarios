package com.angelseb.ventasinventarios.sales.dto;

import com.angelseb.ventasinventarios.sales.entity.Sale;
import com.angelseb.ventasinventarios.sales.entity.SaleItem;

import java.time.Instant;
import java.util.List;

public record SaleResponse(Long id, Instant soldAt, Seller seller, List<Item> items, String totalAmount) {

    public static SaleResponse from(Sale sale, List<SaleItem> items) {
        var user = sale.getUser();
        return new SaleResponse(sale.getId(), sale.getSoldAt(), new Seller(user.getId(), user.getUsername()),
                items.stream().map(Item::from).toList(), sale.getTotalAmount().toPlainString());
    }

    public record Seller(Long id, String username) {
    }

    public record Item(Long id, Long productId, String sku, String productName, int quantity, String unitPrice, String subtotal) {

        private static Item from(SaleItem item) {
            var product = item.getProduct();
            return new Item(item.getId(), product.getId(), product.getSku(), product.getName(), item.getQuantity(),
                    item.getUnitPrice().toPlainString(), item.getLineTotal().toPlainString());
        }
    }
}
