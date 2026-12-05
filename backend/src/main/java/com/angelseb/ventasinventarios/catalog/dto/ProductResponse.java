package com.angelseb.ventasinventarios.catalog.dto;

import com.angelseb.ventasinventarios.catalog.entity.Product;

public record ProductResponse(Long id, String sku, String name, CategoryResponse category, String unitPrice,
                              int stockQuantity, int minimumStock, boolean active, boolean lowStock) {

    public static ProductResponse from(Product product) {
        var category = CategoryResponse.from(product.getCategory());
        boolean lowStock = product.isActive() && category.active()
                && product.getStockQuantity() <= product.getMinimumStock();
        return new ProductResponse(product.getId(), product.getSku(), product.getName(), category,
                product.getUnitPrice().setScale(2).toPlainString(), product.getStockQuantity(),
                product.getMinimumStock(), product.isActive(), lowStock);
    }
}
