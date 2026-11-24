package com.syspyme.company;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class CompanyRepository {

    public record CompanyRow(long id, String nombre, String nit, String correo, String password, String dbName) {
    }

    public record TempCompanyRow(long id, String nombre, String nit, String correo, String password,
            String codigo, LocalDateTime createdAt) {
    }

    private final JdbcTemplate jdbc;

    public CompanyRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<CompanyRow> findByEmail(String correo) {
        return queryCompany("SELECT * FROM empresas WHERE correo = ?", correo);
    }

    public Optional<CompanyRow> findByName(String nombre) {
        return queryCompany("SELECT * FROM empresas WHERE LOWER(nombre) = LOWER(?)", nombre);
    }

    public Optional<TempCompanyRow> findTempByEmail(String correo) {
        return queryTemp("SELECT * FROM temp_Empresas WHERE correo = ?", correo);
    }

    public Optional<TempCompanyRow> findTempByName(String nombre) {
        return queryTemp("SELECT * FROM temp_Empresas WHERE LOWER(nombre) = LOWER(?)", nombre);
    }

    public void createTemp(String nombre, String nit, String correo, String password, int code, LocalDateTime createdAt) {
        jdbc.update("INSERT INTO temp_Empresas (nombre, nit, correo, password, codigo_verificacion, created_at) "
                + "VALUES (?, ?, ?, ?, ?, ?)", nombre, nit, correo, password, code, Timestamp.valueOf(createdAt));
    }

    public void deleteTemp(String correo) {
        jdbc.update("DELETE FROM temp_Empresas WHERE correo = ?", correo);
    }

    public void updateTempCode(String correo, int code, LocalDateTime createdAt) {
        jdbc.update("UPDATE temp_Empresas SET codigo_verificacion = ?, created_at = ? WHERE correo = ?",
                code, Timestamp.valueOf(createdAt), correo);
    }

    public CompanyRow create(String nombre, String nit, String correo, String password, String dbName) {
        jdbc.update("INSERT INTO empresas (nombre, nit, correo, password, db_name) VALUES (?, ?, ?, ?, ?)",
                nombre, nit, correo, password, dbName);
        return findByName(nombre).orElseThrow();
    }

    public void delete(String nombre) {
        jdbc.update("DELETE FROM empresas WHERE nombre = ?", nombre);
    }

    private Optional<CompanyRow> queryCompany(String sql, Object... args) {
        List<CompanyRow> rows = jdbc.query(sql, (resultSet, rowNum) -> new CompanyRow(
                resultSet.getLong("id"),
                resultSet.getString("nombre"),
                resultSet.getString("nit"),
                resultSet.getString("correo"),
                resultSet.getString("password"),
                resultSet.getString("db_name")), args);
        return rows.stream().findFirst();
    }

    private Optional<TempCompanyRow> queryTemp(String sql, Object... args) {
        List<TempCompanyRow> rows = jdbc.query(sql, (resultSet, rowNum) -> new TempCompanyRow(
                resultSet.getLong("id"),
                resultSet.getString("nombre"),
                resultSet.getString("nit"),
                resultSet.getString("correo"),
                resultSet.getString("password"),
                resultSet.getString("codigo_verificacion"),
                resultSet.getTimestamp("created_at").toLocalDateTime()), args);
        return rows.stream().findFirst();
    }
}
