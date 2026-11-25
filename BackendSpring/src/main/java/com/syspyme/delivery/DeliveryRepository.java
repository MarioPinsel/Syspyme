package com.syspyme.delivery;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;

public class DeliveryRepository {

    public record DeliveryRow(long id, String clienteNombre, String direccion, BigDecimal latitud,
            BigDecimal longitud, String productoCode, int cantidad, String estado,
            java.time.LocalDateTime creadoEn, java.time.LocalDateTime actualizadoEn) {
    }

    private final JdbcTemplate jdbc;

    public DeliveryRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public DeliveryRow create(String clienteNombre, String direccion, BigDecimal latitud,
            BigDecimal longitud, String productoCode, int cantidad) {
        Long id = jdbc.queryForObject("""
                INSERT INTO entregas (cliente_nombre, direccion, latitud, longitud, producto_codigo, cantidad, estado)
                VALUES (?, ?, ?, ?, ?, ?, 'PENDIENTE')
                RETURNING id
                """, Long.class, clienteNombre, direccion, latitud, longitud, productoCode, cantidad);
        return findById(id).orElseThrow();
    }

    public List<DeliveryRow> findAll() {
        return jdbc.query("SELECT * FROM entregas ORDER BY id DESC", (rs, rowNum) -> map(rs));
    }

    public Optional<DeliveryRow> findById(long id) {
        return jdbc.query("SELECT * FROM entregas WHERE id = ?", (rs, rowNum) -> map(rs), id)
                .stream().findFirst();
    }

    public DeliveryRow updateStatus(long id, String estado) {
        jdbc.update("UPDATE entregas SET estado = ?, actualizado_en = NOW() WHERE id = ?", estado, id);
        return findById(id).orElseThrow();
    }

    private DeliveryRow map(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new DeliveryRow(
                rs.getLong("id"),
                rs.getString("cliente_nombre"),
                rs.getString("direccion"),
                rs.getBigDecimal("latitud"),
                rs.getBigDecimal("longitud"),
                rs.getString("producto_codigo"),
                rs.getInt("cantidad"),
                rs.getString("estado"),
                rs.getTimestamp("creado_en") == null ? null : rs.getTimestamp("creado_en").toLocalDateTime(),
                rs.getTimestamp("actualizado_en") == null ? null : rs.getTimestamp("actualizado_en").toLocalDateTime());
    }
}
