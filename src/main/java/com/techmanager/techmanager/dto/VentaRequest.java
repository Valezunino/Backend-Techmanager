package com.techmanager.techmanager.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.util.List;

public record VentaRequest(
    @NotNull @Positive Long cajaId,
    @NotNull @Pattern(regexp = "EFECTIVO|DEBITO|CREDITO|TRANSFERENCIA|QR") String medioPago,
    @NotEmpty @Size(max = 100) List<@NotNull @Valid Item> items
) {
    public record Item(
        @NotNull @Positive Long productoId,
        @NotNull @DecimalMin("0.001") @Digits(integer = 9, fraction = 3) BigDecimal cantidad
    ) {}
}
