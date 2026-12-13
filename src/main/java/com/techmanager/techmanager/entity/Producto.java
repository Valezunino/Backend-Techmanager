package com.techmanager.techmanager.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;

@Getter
@Setter
@Entity
@Table(name = "productos")
public class Producto extends BaseEntity {
    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 150)
    @Column(nullable = false, length = 150)
    private String nombre;

    @Size(max = 500)
    @Column(length = 500)
    private String descripcion;

    @NotNull @DecimalMin("0.00") @Digits(integer = 8, fraction = 2)
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal precioCompra;

    @NotNull @DecimalMin("0.00") @Digits(integer = 8, fraction = 2)
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal precioVenta;

    @NotNull @DecimalMin("0.000") @Digits(integer = 9, fraction = 3)
    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal stock;

    @NotNull @Pattern(regexp = "UNIDAD|KG")
    @Column(nullable = false, length = 10)
    private String unidadVenta = "UNIDAD";

    @NotNull @DecimalMin("0.000") @Digits(integer = 9, fraction = 3)
    @Column(nullable = false, precision = 12, scale = 3)
    private BigDecimal stockMinimo = BigDecimal.ZERO;

    @Column(columnDefinition = "TEXT")
    private String imagenUrl;

    @NotNull
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "marca_id")
    private Marca marca;

    @NotNull
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "categoria_id")
    private Categoria categoria;

    @Column(nullable = false)
    private Boolean activo = true;
}
