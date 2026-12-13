package com.techmanager.techmanager.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record MovimientoStockRequest(
    @NotNull @Positive Long productoId,
    @NotNull @Pattern(regexp = "ENTRADA|SALIDA|MERMA") String tipo,
    @NotNull @DecimalMin("0.001") @Digits(integer = 9, fraction = 3) BigDecimal cantidad,
    @NotBlank @Size(max = 250) String motivo
) {}
