package com.angelseb.ventasinventarios.catalog.dto;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public final class CatalogRequests {

    private CatalogRequests() {
    }

    public interface StrictBody {
        @JsonAnySetter
        default void rejectUnknownField(String name, Object value) {
            throw new IllegalArgumentException("El cuerpo contiene un campo no permitido.");
        }
    }

    public record CategoryInput(@NotBlank @Size(max = 100) String name) implements StrictBody {
    }

    public record ProductCreate(@NotBlank @Size(max = 40) String sku, @NotBlank @Size(max = 150) String name,
                                @NotNull @Positive Long categoryId,
                                @NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 17, fraction = 2)
                                BigDecimal unitPrice, @NotNull @PositiveOrZero Integer minimumStock) implements StrictBody {
    }

    public record ProductUpdate(@NotBlank @Size(max = 150) String name, @NotNull @Positive Long categoryId,
                                @NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 17, fraction = 2)
                                BigDecimal unitPrice, @NotNull @PositiveOrZero Integer minimumStock) implements StrictBody {
    }

    public record Status(@NotNull Boolean active) implements StrictBody {
    }
}
