package com.syspyme.user;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;

public class UserRepository {

    public record UserRow(long id, String nombre, String correo, String handle, String password,
            String rol, String codigo, LocalDateTime codigoFecha) {
    }

    public record TempUserRow(long id, String nombre, String correo, String handle, String password,
            String codigo, LocalDateTime createdAt) {
    }

    private final JdbcTemplate jdbc;

    public UserRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<UserRow> findByEmail(String correo) {
        return queryUser("SELECT * FROM usuarios WHERE correo = ?", correo);
    }

    public Optional<UserRow> findByEmailOrHandle(String identifier) {
        return queryUser("SELECT * FROM usuarios WHERE correo = ? OR handle = ?", identifier, identifier);
    }

    public Optional<TempUserRow> findTempByEmail(String correo) {
        List<TempUserRow> rows = jdbc.query("SELECT * FROM temp_Usuarios WHERE correo = ?",
                (resultSet, rowNum) -> new TempUserRow(
                        resultSet.getLong("id"),
                        resultSet.getString("nombre"),
                        resultSet.getString("correo"),
                        resultSet.getString("handle"),
                        resultSet.getString("password"),
                        resultSet.getString("codigo_verificacion"),
                        resultSet.getTimestamp("created_at").toLocalDateTime()),
                correo);
        return rows.stream().findFirst();
    }

    public void createTemp(String nombre, String correo, String handle, String password, int code,
            LocalDateTime createdAt) {
        jdbc.update("INSERT INTO temp_Usuarios (nombre, correo, handle, password, codigo_verificacion, created_at) "
                + "VALUES (?, ?, ?, ?, ?, ?)", nombre, correo, handle, password, code, Timestamp.valueOf(createdAt));
    }

    public void deleteTemp(String correo) {
        jdbc.update("DELETE FROM temp_Usuarios WHERE correo = ?", correo);
    }

    public void updateTempCode(String correo, int code, LocalDateTime createdAt) {
        jdbc.update("UPDATE temp_Usuarios SET codigo_verificacion = ?, created_at = ? WHERE correo = ?",
                code, Timestamp.valueOf(createdAt), correo);
    }

    public UserRow create(String nombre, String correo, String handle, String password, String rol) {
        jdbc.update("INSERT INTO usuarios (nombre, correo, handle, password, rol) VALUES (?, ?, ?, ?, ?)",
                nombre, correo, handle, password, rol);
        return findByEmail(correo).orElseThrow();
    }

    public int count() {
        Integer total = jdbc.queryForObject("SELECT COUNT(*) FROM usuarios", Integer.class);
        return total == null ? 0 : total;
    }

    public void updateLoginCode(String correo, int code, LocalDateTime fecha) {
        jdbc.update("UPDATE usuarios SET codigo_verificacion = ?, codigo_fecha = ? WHERE correo = ?",
                code, Timestamp.valueOf(fecha), correo);
    }

    private Optional<UserRow> queryUser(String sql, Object... args) {
        List<UserRow> rows = jdbc.query(sql, (resultSet, rowNum) -> {
            Timestamp fecha = resultSet.getTimestamp("codigo_fecha");
            return new UserRow(
                    resultSet.getLong("id"),
                    resultSet.getString("nombre"),
                    resultSet.getString("correo"),
                    resultSet.getString("handle"),
                    resultSet.getString("password"),
                    resultSet.getString("rol"),
                    resultSet.getString("codigo_verificacion"),
                    fecha == null ? null : fecha.toLocalDateTime());
        }, args);
        return rows.stream().findFirst();
    }
}
