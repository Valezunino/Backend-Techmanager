package com.techmanager.techmanager.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public final class CajaRequest {
    private CajaRequest() {}

    public record Apertura(
        @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal montoInicial
    ) {}

    public record Movimiento(
        @NotNull @Pattern(regexp = "INGRESO|EGRESO") String tipo,
        @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2) BigDecimal monto,
        @NotBlank @Size(max = 250) String concepto
    ) {}

    public record Cierre(
        @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal efectivoContado
    ) {}
}
