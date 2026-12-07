package com.angelseb.ventasinventarios.catalog.controller;

import com.angelseb.ventasinventarios.common.web.PageResponse;
import com.angelseb.ventasinventarios.catalog.dto.CatalogRequests.CategoryInput;
import com.angelseb.ventasinventarios.catalog.dto.CatalogRequests.Status;
import com.angelseb.ventasinventarios.catalog.dto.CategoryResponse;
import com.angelseb.ventasinventarios.catalog.service.CatalogService;
import com.angelseb.ventasinventarios.security.AuthenticatedUser;
import com.angelseb.ventasinventarios.users.entity.UserRole;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

@RestController
@RequestMapping("/api/categories")
@Tag(name = "Categorías")
class CategoryController {

    private final CatalogService catalog;

    CategoryController(CatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping
    PageResponse<CategoryResponse> list(@AuthenticationPrincipal AuthenticatedUser actor,
            @RequestParam(defaultValue = "") @Size(max = 150) String search,
            @RequestParam(required = false) Boolean active,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(defaultValue = "id,asc") @Size(max = 40) String sort) {
        return catalog.listCategories(search, active, actor.role() == UserRole.VENDEDOR, page, size, sort);
    }

    @GetMapping("/{id}")
    CategoryResponse get(@AuthenticationPrincipal AuthenticatedUser actor, @PathVariable @Positive Long id) {
        return catalog.getCategory(id, actor.role() == UserRole.VENDEDOR);
    }

    @PostMapping
    ResponseEntity<CategoryResponse> create(@Valid @RequestBody CategoryInput request) {
        var category = catalog.createCategory(request.name());
        return ResponseEntity.created(URI.create("/api/categories/" + category.id())).body(category);
    }

    @PutMapping("/{id}")
    CategoryResponse update(@PathVariable @Positive Long id, @Valid @RequestBody CategoryInput request) {
        return catalog.updateCategory(id, request.name());
    }

    @PatchMapping("/{id}/status")
    CategoryResponse setStatus(@PathVariable @Positive Long id, @Valid @RequestBody Status request) {
        return catalog.setCategoryActive(id, request.active());
    }
}
