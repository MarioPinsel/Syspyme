package com.syspyme.inventory;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;

public class InventoryRepository {

    public record ProductRow(long id, String codigo, String tipoProducto, String descripcion,
            BigDecimal precioUnitario) {
    }

    public record InventoryRow(long id, long productId, int cantidad, Timestamp fechaIngreso) {
    }

    public record ProductView(long inventoryId, int cantidad, Timestamp createdAt, ProductRow product) {
    }

    private final JdbcTemplate jdbc;

    public InventoryRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<ProductRow> findProductByCode(String code) {
        List<ProductRow> rows = jdbc.query("SELECT * FROM productos WHERE codigo = ?",
                (rs, rowNum) -> mapProduct(rs), code);
        return rows.stream().findFirst();
    }

    public Optional<ProductRow> findProductById(long id) {
        List<ProductRow> rows = jdbc.query("SELECT * FROM productos WHERE id = ?",
                (rs, rowNum) -> mapProduct(rs), id);
        return rows.stream().findFirst();
    }

    public Optional<ProductRow> findProductByIdOrCode(String value) {
        Optional<ProductRow> byCode = findProductByCode(value);
        if (byCode.isPresent() || !value.matches("\\d+")) {
            return byCode;
        }
        return findProductById(Long.parseLong(value));
    }

    public List<ProductRow> findProductsByType(String type, String descriptionJson) {
        return jdbc.query("SELECT * FROM productos WHERE tipo_producto = ? AND descripcion = ?::jsonb",
                (rs, rowNum) -> mapProduct(rs), type, descriptionJson);
    }

    public List<ProductRow> findProductsByTypeExcept(String type, String descriptionJson, long excludedId) {
        return jdbc.query("SELECT * FROM productos WHERE tipo_producto = ? AND descripcion = ?::jsonb AND id <> ?",
                (rs, rowNum) -> mapProduct(rs), type, descriptionJson, excludedId);
    }

    public Optional<ProductRow> findProductByCodeExcept(String code, long excludedId) {
        List<ProductRow> rows = jdbc.query("SELECT * FROM productos WHERE codigo = ? AND id <> ?",
                (rs, rowNum) -> mapProduct(rs), code, excludedId);
        return rows.stream().findFirst();
    }

    public ProductRow createProduct(String type, String descriptionJson, BigDecimal unitPrice, String code) {
        jdbc.update("INSERT INTO productos (tipo_producto, descripcion, precio_unitario, codigo) "
                + "VALUES (?, ?::jsonb, ?, ?)", type, descriptionJson, unitPrice, code);
        return findProductByCode(code).orElseThrow();
    }

    public void addInventory(long productId, int quantity) {
        jdbc.update("INSERT INTO inventario (id_producto, cantidad) VALUES (?, ?)", productId, quantity);
    }

    public Optional<InventoryRow> findInventoryById(long id) {
        List<InventoryRow> rows = jdbc.query("SELECT * FROM inventario WHERE id = ?",
                (rs, rowNum) -> mapInventory(rs), id);
        return rows.stream().findFirst();
    }

    public List<InventoryRow> findInventoryByProductId(long productId) {
        return jdbc.query("SELECT id, cantidad, fecha_ingreso FROM inventario WHERE id_producto = ? "
                + "ORDER BY fecha_ingreso ASC",
                (rs, rowNum) -> new InventoryRow(rs.getLong("id"), productId, rs.getInt("cantidad"),
                        rs.getTimestamp("fecha_ingreso")),
                productId);
    }

    public int totalStock(long productId) {
        Integer total = jdbc.queryForObject(
                "SELECT COALESCE(SUM(cantidad), 0) FROM inventario WHERE id_producto = ?",
                Integer.class, productId);
        return total == null ? 0 : total;
    }

    public void updateInventoryQuantity(long id, int quantity) {
        jdbc.update("UPDATE inventario SET cantidad = ? WHERE id = ?", quantity, id);
    }

    public void deleteInventoryById(long id) {
        jdbc.update("DELETE FROM inventario WHERE id = ?", id);
    }

    public void deleteInventoryByProduct(long productId) {
        jdbc.update("DELETE FROM inventario WHERE id_producto = ?", productId);
    }

    public boolean productHasSales(long productId) {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM detalles_factura WHERE producto_id = ?", Integer.class, productId);
        return count != null && count > 0;
    }

    public void deleteProduct(long productId) {
        jdbc.update("DELETE FROM productos WHERE id = ?", productId);
    }

    public List<ProductView> findAllProducts() {
        return jdbc.query("""
                SELECT p.id AS product_id, p.codigo AS product_code, p.tipo_producto, p.descripcion,
                       p.precio_unitario, i.id AS inventory_id, i.cantidad, i.fecha_ingreso
                FROM productos p
                LEFT JOIN inventario i ON p.id = i.id_producto
                ORDER BY CASE WHEN i.fecha_ingreso IS NOT NULL THEN 0 ELSE 1 END,
                         i.fecha_ingreso DESC, p.id ASC
                """, (rs, rowNum) -> new ProductView(
                rs.getObject("inventory_id") == null ? 0 : rs.getLong("inventory_id"),
                rs.getObject("cantidad") == null ? 0 : rs.getInt("cantidad"),
                rs.getTimestamp("fecha_ingreso"),
                new ProductRow(
                        rs.getLong("product_id"),
                        rs.getString("product_code"),
                        rs.getString("tipo_producto"),
                        rs.getString("descripcion"),
                        rs.getBigDecimal("precio_unitario"))));
    }

    public void updateProduct(long id, String code, String type, String descriptionJson, BigDecimal unitPrice) {
        StringBuilder sql = new StringBuilder("UPDATE productos SET ");
        java.util.List<Object> values = new java.util.ArrayList<>();
        if (code != null) {
            sql.append("codigo = ?, ");
            values.add(code);
        }
        if (type != null) {
            sql.append("tipo_producto = ?, ");
            values.add(type);
        }
        if (descriptionJson != null) {
            sql.append("descripcion = ?::jsonb, ");
            values.add(descriptionJson);
        }
        if (unitPrice != null) {
            sql.append("precio_unitario = ?, ");
            values.add(unitPrice);
        }
        sql.setLength(sql.length() - 2);
        sql.append(" WHERE id = ?");
        values.add(id);
        jdbc.update(sql.toString(), values.toArray());
    }

    private ProductRow mapProduct(ResultSet rs) throws SQLException {
        return new ProductRow(
                rs.getLong("id"),
                rs.getString("codigo"),
                rs.getString("tipo_producto"),
                rs.getString("descripcion"),
                rs.getBigDecimal("precio_unitario"));
    }

    private InventoryRow mapInventory(ResultSet rs) throws SQLException {
        return new InventoryRow(
                rs.getLong("id"),
                rs.getLong("id_producto"),
                rs.getInt("cantidad"),
                rs.getTimestamp("fecha_ingreso"));
    }
}
