package com.techmanager.techmanager.service;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class EstadisticaService {
    private static final ZoneId ZONA = ZoneId.of("America/Argentina/Buenos_Aires");
    private final JdbcTemplate jdbc;

    public EstadisticaService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Map<String, Object> diaria(LocalDate fecha) {
        LocalDate dia = fecha == null ? LocalDate.now(ZONA) : fecha;
        OffsetDateTime desde = inicio(dia);
        OffsetDateTime hasta = inicio(dia.plusDays(1));
        Map<String, Object> resultado = resumen(desde, hasta);
        resultado.put("fecha", dia.toString());
        resultado.put("medios_pago", medios(desde, hasta));
        resultado.put("productos", productos(desde, hasta));
        return resultado;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Map<String, Object> periodo(LocalDate desde, LocalDate hasta) {
        LocalDate hoy = LocalDate.now(ZONA);
        if (desde == null || hasta == null || desde.isAfter(hasta) || hasta.isAfter(hoy)) {
            throw new IllegalArgumentException("Seleccioná un rango válido que no incluya fechas futuras.");
        }
        long dias = ChronoUnit.DAYS.between(desde, hasta) + 1;
        if (dias > 30) {
            throw new IllegalArgumentException("El período no puede superar los 30 días.");
        }
        OffsetDateTime inicio = inicio(desde);
        OffsetDateTime fin = inicio(hasta.plusDays(1));
        Map<String, Object> resultado = resumen(inicio, fin);
        resultado.put("desde", desde.toString());
        resultado.put("hasta", hasta.toString());
        resultado.put("medios_pago", medios(inicio, fin));
        resultado.put("productos", productos(inicio, fin));
        resultado.put("categorias", jdbc.queryForList("""
            SELECT c.id AS categoria_id, c.nombre AS categoria, SUM(d.subtotal) AS total
            FROM detalle_ventas d JOIN ventas v ON v.id = d.venta_id
            JOIN productos p ON p.id = d.producto_id
            JOIN categorias c ON c.id = p.categoria_id
            WHERE v.fecha >= ? AND v.fecha < ?
            GROUP BY c.id, c.nombre ORDER BY total DESC, c.id
            """, inicio, fin));
        resultado.put("evolucion", jdbc.queryForList("""
            SELECT CAST(fecha AT TIME ZONE 'America/Argentina/Buenos_Aires' AS date)::text AS fecha,
                   SUM(total) AS total
            FROM ventas WHERE fecha >= ? AND fecha < ?
            GROUP BY 1 ORDER BY 1
            """, inicio, fin));
        resultado.put("anterior", resumen(inicio(desde.minusDays(dias)), inicio));
        return resultado;
    }

    private OffsetDateTime inicio(LocalDate dia) {
        return dia.atStartOfDay(ZONA).toOffsetDateTime();
    }

    private Map<String, Object> resumen(OffsetDateTime desde, OffsetDateTime hasta) {
        Map<String, Object> resultado = new LinkedHashMap<>(jdbc.queryForMap("""
            SELECT COUNT(*) AS cantidad_ventas, COALESCE(SUM(total),0) AS total_vendido,
                   COALESCE(ROUND(AVG(total),2),0) AS ticket_promedio
            FROM ventas WHERE fecha >= ? AND fecha < ?
            """, desde, hasta));
        resultado.putAll(jdbc.queryForMap("""
            SELECT COALESCE(SUM(monto) FILTER (WHERE tipo = 'INGRESO'),0) AS ingresos,
                   COALESCE(SUM(monto) FILTER (WHERE tipo = 'EGRESO'),0) AS egresos
            FROM movimientos_caja WHERE fecha >= ? AND fecha < ?
            """, desde, hasta));
        return resultado;
    }

    private List<Map<String, Object>> medios(OffsetDateTime desde, OffsetDateTime hasta) {
        return jdbc.queryForList("""
            SELECT medio_pago, COUNT(*) AS cantidad_ventas, SUM(total) AS total
            FROM ventas WHERE fecha >= ? AND fecha < ? GROUP BY medio_pago ORDER BY medio_pago
            """, desde, hasta);
    }

    private List<Map<String, Object>> productos(OffsetDateTime desde, OffsetDateTime hasta) {
        return jdbc.queryForList("""
            SELECT d.producto_id, d.nombre_producto, d.unidad_venta, SUM(d.cantidad) AS cantidad, SUM(d.subtotal) AS total
            FROM detalle_ventas d JOIN ventas v ON v.id = d.venta_id
            WHERE v.fecha >= ? AND v.fecha < ?
            GROUP BY d.producto_id, d.nombre_producto, d.unidad_venta
            ORDER BY total DESC, d.producto_id, d.nombre_producto LIMIT 10
            """, desde, hasta);
    }
}
