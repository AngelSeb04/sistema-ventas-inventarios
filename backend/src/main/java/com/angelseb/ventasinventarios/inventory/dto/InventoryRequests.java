package com.angelseb.ventasinventarios.inventory.dto;

import com.angelseb.ventasinventarios.common.web.StrictBody;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public final class InventoryRequests {

    private InventoryRequests() {
    }

    public record Entry(@NotNull @Positive Long productId,
                        @NotNull @Positive @Digits(integer = 10, fraction = 0)
                        @DecimalMax("2147483647") BigDecimal quantity,
                        @NotBlank @Size(max = 250) String reason) implements StrictBody {
    }

    public record Adjustment(@NotNull @Positive Long productId,
                             @NotNull @Positive @Digits(integer = 10, fraction = 0)
                             @DecimalMax("2147483647") BigDecimal quantity,
                             @NotNull Direction direction,
                             @NotBlank @Size(max = 250) String reason) implements StrictBody {
    }

    public enum Direction {
        INCREASE,
        DECREASE
    }
}
