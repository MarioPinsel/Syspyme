package com.syspyme.sale;

import java.math.BigDecimal;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;

public class SalesRepository {

    public record ReceiptRow(long id, String facturaXml, String cufe) {
    }

    private final JdbcTemplate jdbc;

    public SalesRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long createReceipt(long customerId, long userId, String paymentMethod, String paymentType,
            BigDecimal subTotal, BigDecimal taxes, int creditTerm, BigDecimal total, String firma) {
        Long id = jdbc.queryForObject("""
                INSERT INTO facturas
                (cliente_id, usuario_id, forma_pago, medio_pago, plazo_credito, sub_total, impuestos,
                 precio_total, cufe, firma_digital)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, NULL, ?)
                RETURNING id
                """, Long.class, customerId, userId, paymentType, paymentMethod, creditTerm, subTotal, taxes, total,
                firma);
        return id == null ? 0 : id;
    }

    public void createDetail(long receiptId, long productId, String type, String description,
            int units, BigDecimal unitPrice, BigDecimal total) {
        jdbc.update("""
                INSERT INTO detalles_factura
                (factura_id, producto_id, tipo_producto, descripcion, unidades, valor_unitario, total)
                VALUES (?, ?, ?, ?::jsonb, ?, ?, ?)
                """, receiptId, productId, type, description, units, unitPrice, total);
    }

    public void updateXml(long receiptId, String cufe, String xml) {
        jdbc.update("UPDATE facturas SET cufe = ?, factura_xml = ?::xml WHERE id = ?",
                cufe, xml, receiptId);
    }

    public Optional<ReceiptRow> findById(long id) {
        return jdbc.query("SELECT id, factura_xml, cufe FROM facturas WHERE id = ?",
                (rs, rowNum) -> new ReceiptRow(rs.getLong("id"), rs.getString("factura_xml"),
                        rs.getString("cufe")),
                id).stream().findFirst();
    }
}
