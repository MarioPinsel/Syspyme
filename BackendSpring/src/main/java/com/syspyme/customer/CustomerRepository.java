package com.syspyme.customer;

import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;

public class CustomerRepository {

    public record CustomerRow(long id, String nombre, String documento, String telefono, String correo) {
    }

    private final JdbcTemplate jdbc;

    public CustomerRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<CustomerRow> findByDocument(String document) {
        return query("SELECT * FROM clientes WHERE documento = ?", document);
    }

    public Optional<CustomerRow> findById(long id) {
        return query("SELECT * FROM clientes WHERE id = ?", id);
    }

    public List<CustomerRow> findAll() {
        return jdbc.query("SELECT * FROM clientes ORDER BY id ASC", (rs, rowNum) -> map(rs));
    }

    public CustomerRow create(String name, String document, String phone, String email) {
        jdbc.update("INSERT INTO clientes (nombre, documento, telefono, correo) VALUES (?, ?, ?, ?)",
                name, document, phone, email);
        return findByDocument(document).orElseThrow();
    }

    public CustomerRow update(long id, String name, String document, String phone, String email) {
        StringBuilder sql = new StringBuilder("UPDATE clientes SET ");
        java.util.List<Object> values = new java.util.ArrayList<>();
        if (name != null) {
            sql.append("nombre = ?, ");
            values.add(name);
        }
        if (document != null) {
            sql.append("documento = ?, ");
            values.add(document);
        }
        if (phone != null) {
            sql.append("telefono = ?, ");
            values.add(phone);
        }
        if (email != null) {
            sql.append("correo = ?, ");
            values.add(email);
        }
        sql.setLength(sql.length() - 2);
        sql.append(" WHERE id = ?");
        values.add(id);
        jdbc.update(sql.toString(), values.toArray());
        return findById(id).orElseThrow();
    }

    private Optional<CustomerRow> query(String sql, Object... args) {
        List<CustomerRow> rows = jdbc.query(sql, (rs, rowNum) -> map(rs), args);
        return rows.stream().findFirst();
    }

    private CustomerRow map(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new CustomerRow(
                rs.getLong("id"),
                rs.getString("nombre"),
                rs.getString("documento"),
                rs.getString("telefono"),
                rs.getString("correo"));
    }
}
