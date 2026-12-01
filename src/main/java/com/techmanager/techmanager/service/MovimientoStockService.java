package com.techmanager.techmanager.service;

import com.techmanager.techmanager.dto.MovimientoStockRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Service
public class MovimientoStockService {
    private final JdbcTemplate jdbc;

    public MovimientoStockService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listar(Long productoId) {
        return jdbc.queryForList("SELECT id, producto_id, usuario_id, fecha, tipo, cantidad, motivo, venta_id FROM movimientos_stock WHERE producto_id = ? ORDER BY fecha DESC, id DESC LIMIT 200", productoId);
    }

    @Transactional
    public Map<String, Object> registrar(MovimientoStockRequest request, String email) {
        long usuarioId = usuarioActivo(email);
        ProductoStock producto = bloquearProducto(request.productoId());
        validarCantidad(producto, request.cantidad());
        BigDecimal nuevoStock = "ENTRADA".equals(request.tipo())
            ? producto.stock().add(request.cantidad()) : producto.stock().subtract(request.cantidad());
        actualizarStock(producto.id(), nuevoStock);
        Long id = jdbc.queryForObject("INSERT INTO movimientos_stock (producto_id, usuario_id, tipo, cantidad, motivo) VALUES (?, ?, ?, ?, ?) RETURNING id", Long.class,
            producto.id(), usuarioId, request.tipo(), request.cantidad(), request.motivo().trim());
        return Map.of("id", id, "productoId", producto.id(), "stock", nuevoStock);
    }

    long usuarioActivo(String email) {
        List<Long> ids = jdbc.queryForList("SELECT id FROM usuarios WHERE lower(email) = lower(?) AND activo = true", Long.class, email);
        if (ids.size() != 1) throw new IllegalArgumentException("Usuario no disponible");
        return ids.get(0);
    }

    ProductoStock bloquearProducto(Long id) {
        return jdbc.query("SELECT id, nombre, unidad_venta, stock, precio_venta, activo FROM productos WHERE id = ? FOR UPDATE",
            (rs, n) -> new ProductoStock(rs.getLong("id"), rs.getString("nombre"), rs.getString("unidad_venta"), rs.getBigDecimal("stock"), rs.getBigDecimal("precio_venta"), rs.getBoolean("activo")), id)
            .stream().findFirst().orElseThrow(() -> new IllegalArgumentException("Producto no encontrado: " + id));
    }

    void validarCantidad(ProductoStock producto, BigDecimal cantidad) {
        if (!producto.activo()) throw new IllegalArgumentException("Producto inactivo: " + producto.nombre());
        if (cantidad.signum() <= 0 || cantidad.stripTrailingZeros().scale() > 3)
            throw new IllegalArgumentException("Cantidad inválida");
        if ("UNIDAD".equals(producto.unidad()) && cantidad.stripTrailingZeros().scale() > 0)
            throw new IllegalArgumentException("La cantidad debe ser entera: " + producto.nombre());
    }

    void actualizarStock(Long id, BigDecimal stock) {
        if (stock.signum() < 0) throw new IllegalArgumentException("Stock insuficiente");
        if (stock.compareTo(new BigDecimal("999999999.999")) > 0)
            throw new IllegalArgumentException("Stock supera el máximo permitido");
        jdbc.update("UPDATE productos SET stock = ? WHERE id = ?", stock, id);
    }

    record ProductoStock(Long id, String nombre, String unidad, BigDecimal stock, BigDecimal precio, boolean activo) {}
}
