package com.techmanager.techmanager.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;

@Service
public class EstadisticaService {
    private static final ZoneId ZONA = ZoneId.of("America/Argentina/Buenos_Aires");
    private final JdbcTemplate jdbc;
    public EstadisticaService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Map<String, Object> diaria(LocalDate fecha) {
        LocalDate dia = fecha == null ? LocalDate.now(ZONA) : fecha;
        OffsetDateTime desde = dia.atStartOfDay(ZONA).toOffsetDateTime();
        OffsetDateTime hasta = dia.plusDays(1).atStartOfDay(ZONA).toOffsetDateTime();
        Map<String, Object> resultado = new LinkedHashMap<>(jdbc.queryForMap("""
            SELECT COUNT(*) AS cantidad_ventas, COALESCE(SUM(total),0) AS total_vendido,
                   COALESCE(ROUND(AVG(total),2),0) AS ticket_promedio
            FROM ventas WHERE fecha >= ? AND fecha < ?
            """, desde, hasta));
        resultado.put("fecha", dia.toString());
        resultado.put("medios_pago", jdbc.queryForList("""
            SELECT medio_pago, COUNT(*) AS cantidad_ventas, SUM(total) AS total
            FROM ventas WHERE fecha >= ? AND fecha < ? GROUP BY medio_pago ORDER BY medio_pago
            """, desde, hasta));
        resultado.put("productos", jdbc.queryForList("""
            SELECT d.producto_id, d.nombre_producto, d.unidad_venta, SUM(d.cantidad) AS cantidad, SUM(d.subtotal) AS total
            FROM detalle_ventas d JOIN ventas v ON v.id = d.venta_id
            WHERE v.fecha >= ? AND v.fecha < ?
            GROUP BY d.producto_id, d.nombre_producto, d.unidad_venta
            ORDER BY total DESC, d.producto_id, d.nombre_producto LIMIT 10
            """, desde, hasta));
        resultado.putAll(jdbc.queryForMap("""
            SELECT COALESCE(SUM(monto) FILTER (WHERE tipo = 'INGRESO'),0) AS ingresos,
                   COALESCE(SUM(monto) FILTER (WHERE tipo = 'EGRESO'),0) AS egresos
            FROM movimientos_caja WHERE fecha >= ? AND fecha < ?
            """, desde, hasta));
        return resultado;
    }
}
