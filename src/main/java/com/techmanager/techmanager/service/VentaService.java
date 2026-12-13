package com.techmanager.techmanager.service;

import com.techmanager.techmanager.dto.VentaRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Service
public class VentaService {
    private final JdbcTemplate jdbc;
    private final MovimientoStockService stock;
    public VentaService(JdbcTemplate jdbc, MovimientoStockService stock) {
        this.jdbc = jdbc;
        this.stock = stock;
    }

    @Transactional
    public Map<String, Object> registrar(VentaRequest request, String email) {
        long usuarioId = stock.usuarioActivo(email);
        // El cierre de caja debe usar el mismo bloqueo de fila.
        List<Long> cajas = jdbc.queryForList("SELECT id FROM cajas WHERE id = ? AND fecha_cierre IS NULL FOR UPDATE", Long.class, request.cajaId());
        if (cajas.isEmpty()) throw new IllegalArgumentException("La caja no está abierta");
        // Orden fijo de bloqueo y suma de líneas repetidas.
        Map<Long, BigDecimal> cantidades = new TreeMap<>();
        for (VentaRequest.Item item : request.items()) cantidades.merge(item.productoId(), item.cantidad(), BigDecimal::add);
        List<Linea> lineas = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (var item : cantidades.entrySet()) {
            var producto = stock.bloquearProducto(item.getKey());
            BigDecimal cantidad = item.getValue();
            stock.validarCantidad(producto, cantidad);
            if (producto.stock().compareTo(cantidad) < 0)
                throw new IllegalArgumentException("Stock insuficiente: " + producto.nombre());
            BigDecimal subtotal = producto.precio().multiply(cantidad).setScale(2, RoundingMode.HALF_UP);
            total = total.add(subtotal);
            lineas.add(new Linea(producto, cantidad, subtotal));
        }
        if (total.compareTo(new BigDecimal("999999999999.99")) > 0)
            throw new IllegalArgumentException("Total supera el máximo permitido");
        Long ventaId = jdbc.queryForObject("INSERT INTO ventas (caja_id, usuario_id, medio_pago, total) VALUES (?, ?, ?, ?) RETURNING id", Long.class,
            request.cajaId(), usuarioId, request.medioPago(), total);
        for (Linea linea : lineas) {
            var p = linea.producto();
            jdbc.update("INSERT INTO detalle_ventas (venta_id, producto_id, nombre_producto, unidad_venta, cantidad, precio_unitario, subtotal) VALUES (?, ?, ?, ?, ?, ?, ?)",
                ventaId, p.id(), p.nombre(), p.unidad(), linea.cantidad(), p.precio(), linea.subtotal());
            stock.actualizarStock(p.id(), p.stock().subtract(linea.cantidad()));
            jdbc.update("INSERT INTO movimientos_stock (producto_id, usuario_id, tipo, cantidad, motivo, venta_id) VALUES (?, ?, 'VENTA', ?, 'Venta registrada', ?)",
                p.id(), usuarioId, linea.cantidad(), ventaId);
        }
        return Map.of("id", ventaId, "cajaId", request.cajaId(), "medioPago", request.medioPago(), "total", total);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listar() {
        return jdbc.queryForList("SELECT id, caja_id, usuario_id, fecha, medio_pago, total FROM ventas ORDER BY fecha DESC, id DESC LIMIT 200");
    }

    @Transactional(readOnly = true)
    public Map<String, Object> detalle(Long id) {
        List<Map<String, Object>> ventas = jdbc.queryForList("SELECT id, caja_id, usuario_id, fecha, medio_pago, total FROM ventas WHERE id = ?", id);
        if (ventas.isEmpty()) throw new IllegalArgumentException("Venta no encontrada");
        Map<String, Object> resultado = new LinkedHashMap<>(ventas.get(0));
        resultado.put("items", jdbc.queryForList("SELECT id, producto_id, nombre_producto, unidad_venta, cantidad, precio_unitario, subtotal FROM detalle_ventas WHERE venta_id = ? ORDER BY id", id));
        return resultado;
    }

    private record Linea(MovimientoStockService.ProductoStock producto, BigDecimal cantidad, BigDecimal subtotal) {}
}
