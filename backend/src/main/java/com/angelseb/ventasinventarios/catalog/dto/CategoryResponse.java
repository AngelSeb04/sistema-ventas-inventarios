package com.angelseb.ventasinventarios.catalog.dto;

import com.angelseb.ventasinventarios.catalog.entity.Category;

public record CategoryResponse(Long id, String name, boolean active) {

    public static CategoryResponse from(Category category) {
        return new CategoryResponse(category.getId(), category.getName(), category.isActive());
    }
}
