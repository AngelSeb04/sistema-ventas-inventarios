package com.angelseb.ventasinventarios.catalog.service;

import com.angelseb.ventasinventarios.common.web.PageResponse;
import com.angelseb.ventasinventarios.common.persistence.PostgresLockTimeout;
import com.angelseb.ventasinventarios.catalog.dto.CatalogRequests.ProductCreate;
import com.angelseb.ventasinventarios.catalog.dto.CatalogRequests.ProductUpdate;
import com.angelseb.ventasinventarios.catalog.dto.CategoryResponse;
import com.angelseb.ventasinventarios.catalog.dto.ProductResponse;
import com.angelseb.ventasinventarios.catalog.entity.Category;
import com.angelseb.ventasinventarios.catalog.entity.Product;
import com.angelseb.ventasinventarios.catalog.repository.CategoryRepository;
import com.angelseb.ventasinventarios.catalog.repository.ProductRepository;
import com.angelseb.ventasinventarios.common.error.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Service
@Transactional(readOnly = true)
public class CatalogService {

    private static final Set<String> CATEGORY_SORT = Set.of("id", "name", "active");
    private static final Set<String> PRODUCT_SORT = Set.of("id", "name", "sku", "unitPrice", "stockQuantity", "minimumStock", "active");

    private final CategoryRepository categories;
    private final ProductRepository products;
    private final PostgresLockTimeout lockTimeout;
    private final long lockTimeoutMs;

    public CatalogService(CategoryRepository categories, ProductRepository products, PostgresLockTimeout lockTimeout,
            @Value("${CATALOG_LOCK_TIMEOUT_MS:5000}") long lockTimeoutMs) {
        this.categories = categories;
        this.products = products;
        this.lockTimeout = lockTimeout;
        this.lockTimeoutMs = lockTimeoutMs;
    }

    public PageResponse<CategoryResponse> listCategories(String term, Boolean active, boolean visibleOnly,
            int page, int size, String sort) {
        var pageable = PageResponse.request(page, size, sort, CATEGORY_SORT);
        return PageResponse.from(categories.search(term.strip(), active, visibleOnly, pageable).map(CategoryResponse::from));
    }

    public CategoryResponse getCategory(Long id, boolean visibleOnly) {
        return categories.findById(id).filter(category -> !visibleOnly || category.isActive())
                .map(CategoryResponse::from).orElseThrow(CatalogService::categoryNotFound);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CategoryResponse createCategory(String name) {
        configureLockTimeout();
        return CategoryResponse.from(categories.save(new Category(validateText(name, 100))));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CategoryResponse updateCategory(Long id, String name) {
        configureLockTimeout();
        Category category = lockCategory(id);
        category.rename(validateText(name, 100));
        return CategoryResponse.from(category);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CategoryResponse setCategoryActive(Long id, boolean active) {
        configureLockTimeout();
        Category category = lockCategory(id);
        if (!active && products.existsByCategoryIdAndActiveTrue(id)) {
            throw new ApiException(HttpStatus.CONFLICT, "CATEGORY_HAS_ACTIVE_PRODUCTS",
                    "Desactiva o reasigna los productos activos antes de desactivar la categoría.");
        }
        category.setActive(active);
        return CategoryResponse.from(category);
    }

    public PageResponse<ProductResponse> listProducts(String term, Long categoryId, Boolean active, boolean lowStock,
            boolean visibleOnly, int page, int size, String sort) {
        var pageable = PageResponse.request(page, size, sort, PRODUCT_SORT);
        return PageResponse.from(products.search(term.strip(), categoryId, active, lowStock, visibleOnly, pageable)
                .map(ProductResponse::from));
    }

    public ProductResponse getProduct(Long id, boolean visibleOnly) {
        return products.findVisibleById(id, visibleOnly).map(ProductResponse::from).orElseThrow(CatalogService::productNotFound);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ProductResponse createProduct(ProductCreate request) {
        configureLockTimeout();
        String sku = validateText(Product.normalizeSku(request.sku()), 40);
        Category category = lockCategory(request.categoryId());
        requireActiveCategory(category);
        return ProductResponse.from(products.save(new Product(category, sku, validateText(request.name(), 150),
                request.unitPrice(), request.minimumStock())));
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ProductResponse updateProduct(Long id, ProductUpdate request) {
        configureLockTimeout();
        Product product = lockProduct(id);
        Category category = lockCategory(request.categoryId());
        if (product.isActive()) {
            requireActiveCategory(category);
        }
        product.updateDetails(category, validateText(request.name(), 150), request.unitPrice(), request.minimumStock());
        return ProductResponse.from(product);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ProductResponse setProductActive(Long id, boolean active) {
        configureLockTimeout();
        Product product = lockProduct(id);
        if (active) {
            requireActiveCategory(lockCategory(product.getCategory().getId()));
        }
        product.setActive(active);
        return ProductResponse.from(product);
    }

    private void configureLockTimeout() {
        lockTimeout.apply(lockTimeoutMs);
    }

    private Product lockProduct(Long id) {
        return products.lockById(id).orElseThrow(CatalogService::productNotFound);
    }

    private Category lockCategory(Long id) {
        return categories.lockById(id).orElseThrow(CatalogService::categoryNotFound);
    }

    private static void requireActiveCategory(Category category) {
        if (!category.isActive()) {
            throw new ApiException(HttpStatus.CONFLICT, "CATEGORY_INACTIVE", "El producto activo requiere una categoría activa.");
        }
    }

    private static ApiException productNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND", "No se encontró el producto.");
    }

    private static ApiException categoryNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "CATEGORY_NOT_FOUND", "No se encontró la categoría.");
    }

    private static String validateText(String value, int limit) {
        String normalized = value.strip();
        if (normalized.isBlank() || normalized.length() > limit || normalized.codePoints().anyMatch(Character::isISOControl)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", "El nombre o SKU no es válido.");
        }
        return normalized;
    }
}
