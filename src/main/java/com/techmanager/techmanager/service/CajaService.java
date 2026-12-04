package com.techmanager.techmanager.service;

import com.techmanager.techmanager.dto.CajaRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.*;

@Service
public class CajaService {
    private final JdbcTemplate jdbc;
    public CajaService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Transactional(readOnly = true)
    public Map<String, Object> abierta() {
        List<Long> ids = jdbc.queryForList("SELECT id FROM cajas WHERE fecha_cierre IS NULL", Long.class);
        return ids.isEmpty() ? null : resumen(ids.get(0));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listar() {
        return jdbc.queryForList("SELECT id, fecha_apertura, fecha_cierre, monto_inicial, efectivo_contado FROM cajas ORDER BY id DESC LIMIT 100");
    }

    @Transactional(readOnly = true)
    public Map<String, Object> detalle(Long id) {
        return resumen(id);
    }

    @Transactional
    public Map<String, Object> abrir(CajaRequest.Apertura datos, String email) {
        long usuarioId = usuarioActivo(email);
        if (Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM cajas WHERE fecha_cierre IS NULL)", Boolean.class)))
            throw new IllegalStateException("Ya existe una caja abierta");
        // El índice único de 04_caja.sql también impide aperturas simultáneas.
        Long id = jdbc.queryForObject("INSERT INTO cajas (usuario_apertura_id, monto_inicial) VALUES (?, ?) RETURNING id", Long.class, usuarioId, datos.montoInicial());
        return resumen(id);
    }

    @Transactional
    public Map<String, Object> movimiento(Long id, CajaRequest.Movimiento datos, String email) {
        long usuarioId = usuarioActivo(email);
        bloquearAbierta(id);
        BigDecimal esperado = efectivoEsperado(id);
        if ("EGRESO".equals(datos.tipo()) && esperado.compareTo(datos.monto()) < 0)
            throw new IllegalArgumentException("No hay efectivo suficiente para el egreso");
        jdbc.update("INSERT INTO movimientos_caja (caja_id, usuario_id, tipo, monto, concepto) VALUES (?, ?, ?, ?, ?)",
            id, usuarioId, datos.tipo(), datos.monto(), datos.concepto().trim());
        return resumen(id);
    }

    @Transactional
    public Map<String, Object> cerrar(Long id, CajaRequest.Cierre datos, String email) {
        long usuarioId = usuarioActivo(email);
        bloquearAbierta(id);
        // VentaService bloquea la misma fila; no se puede vender durante el cierre.
        jdbc.update("UPDATE cajas SET fecha_cierre = clock_timestamp(), usuario_cierre_id = ?, efectivo_contado = ? WHERE id = ?",
            usuarioId, datos.efectivoContado(), id);
        return resumen(id);
    }

    private long usuarioActivo(String email) {
        List<Long> ids = jdbc.queryForList("SELECT id FROM usuarios WHERE lower(email) = lower(?) AND activo = true", Long.class, email);
        if (ids.size() != 1) throw new IllegalArgumentException("Usuario no disponible");
        return ids.get(0);
    }

    private void bloquearAbierta(Long id) {
        // Mismo orden de bloqueo que el registro de ventas: primero la caja.
        if (jdbc.queryForList("SELECT id FROM cajas WHERE id = ? AND fecha_cierre IS NULL FOR UPDATE", Long.class, id).isEmpty())
            throw new IllegalStateException("La caja no está abierta");
    }

    private BigDecimal efectivoEsperado(Long id) {
        return jdbc.queryForObject("""
            SELECT c.monto_inicial
              + COALESCE((SELECT SUM(total) FROM ventas WHERE caja_id = c.id AND medio_pago = 'EFECTIVO'), 0)
              + COALESCE((SELECT SUM(CASE WHEN tipo = 'INGRESO' THEN monto ELSE -monto END) FROM movimientos_caja WHERE caja_id = c.id), 0)
            FROM cajas c WHERE c.id = ?
            """, BigDecimal.class, id);
    }

    private Map<String, Object> resumen(Long id) {
        // Una consulta para que importes y estado correspondan a la misma instantánea.
        List<Map<String, Object>> filas = jdbc.queryForList("""
            SELECT c.id, c.fecha_apertura, c.fecha_cierre, c.usuario_apertura_id, c.usuario_cierre_id,
                   c.monto_inicial, c.efectivo_contado,
                   COALESCE(v.ventas_efectivo,0) AS ventas_efectivo,
                   COALESCE(v.ventas_otros,0) AS ventas_otros,
                   COALESCE(v.total_ventas,0) AS total_ventas,
                   COALESCE(m.ingresos,0) AS ingresos, COALESCE(m.egresos,0) AS egresos,
                   c.monto_inicial + COALESCE(v.ventas_efectivo,0) + COALESCE(m.ingresos,0) - COALESCE(m.egresos,0) AS efectivo_esperado,
                   c.efectivo_contado - (c.monto_inicial + COALESCE(v.ventas_efectivo,0) + COALESCE(m.ingresos,0) - COALESCE(m.egresos,0)) AS diferencia
            FROM cajas c
            LEFT JOIN LATERAL (
              SELECT SUM(total) FILTER (WHERE medio_pago = 'EFECTIVO') AS ventas_efectivo,
                     SUM(total) FILTER (WHERE medio_pago <> 'EFECTIVO') AS ventas_otros,
                     SUM(total) AS total_ventas FROM ventas WHERE caja_id = c.id
            ) v ON TRUE
            LEFT JOIN LATERAL (
              SELECT SUM(monto) FILTER (WHERE tipo = 'INGRESO') AS ingresos,
                     SUM(monto) FILTER (WHERE tipo = 'EGRESO') AS egresos FROM movimientos_caja WHERE caja_id = c.id
            ) m ON TRUE WHERE c.id = ?
            """, id);
        if (filas.isEmpty()) throw new IllegalArgumentException("Caja no encontrada");
        Map<String, Object> resultado = new LinkedHashMap<>(filas.get(0));
        resultado.put("movimientos", jdbc.queryForList("SELECT id, usuario_id, fecha, tipo, monto, concepto FROM movimientos_caja WHERE caja_id = ? ORDER BY id DESC LIMIT 200", id));
        return resultado;
    }
}
