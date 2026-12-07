package com.angelseb.ventasinventarios.sales.dto;

import com.angelseb.ventasinventarios.common.web.StrictBody;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.util.List;

public record SaleRequest(@NotEmpty List<@NotNull @Valid Item> items) implements StrictBody {

    public record Item(
            @Schema(type = "integer", format = "int64")
            @NotNull @Positive @Digits(integer = 19, fraction = 0) @DecimalMax("9223372036854775807") BigDecimal productId,
            @Schema(type = "integer", format = "int32")
            @NotNull @Positive @Digits(integer = 10, fraction = 0) @DecimalMax("2147483647") BigDecimal quantity)
            implements StrictBody {
    }
}
