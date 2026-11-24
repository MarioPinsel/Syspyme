package com.syspyme.tenant;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.stereotype.Component;

import com.syspyme.common.ApiException;
import com.syspyme.config.AppProperties;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import jakarta.annotation.PreDestroy;

@Component
public class TenantDataSourceRegistry {

    public record TenantHandle(String dbName, HikariDataSource dataSource, JdbcTemplate jdbc) {
    }

    private final JdbcTemplate core;
    private final AppProperties properties;
    private final ResourceLoader resourceLoader;
    private final String host;
    private final String port;
    private final String username;
    private final String password;
    private final Map<String, TenantHandle> handles = new ConcurrentHashMap<>();

    public TenantDataSourceRegistry(
            JdbcTemplate core,
            AppProperties properties,
            ResourceLoader resourceLoader,
            @Value("${DB_HOST:127.0.0.1}") String host,
            @Value("${DB_PORT:5432}") String port,
            @Value("${spring.datasource.username}") String username,
            @Value("${spring.datasource.password}") String password) {
        this.core = core;
        this.properties = properties;
        this.resourceLoader = resourceLoader;
        this.host = host;
        this.port = port;
        this.username = username;
        this.password = password;
    }

    public TenantHandle get(String companyName) {
        List<String> rows = core.query(
                "SELECT db_name FROM empresas WHERE LOWER(nombre) = LOWER(?)",
                (resultSet, rowNum) -> resultSet.getString("db_name"),
                companyName);

        String dbName = rows.isEmpty() || rows.get(0) == null
                ? TenantNames.normalizeDbName(companyName)
                : rows.get(0);

        if (rows.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Empresa no encontrada.");
        }

        return handles.computeIfAbsent(dbName, name -> createHandle(name, false));
    }

    public TenantHandle provision(String companyName, String dbName) {
        String safeName = dbName == null ? TenantNames.normalizeDbName(companyName) : dbName;
        if (!TenantNames.isSafeDbName(safeName)) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Nombre de base de datos inválido.");
        }

        boolean created = false;
        try (Connection connection = DriverManager.getConnection(adminUrl(), username, password)) {
            boolean exists;
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT 1 FROM pg_database WHERE datname = ?")) {
                statement.setString(1, safeName);
                try (ResultSet resultSet = statement.executeQuery()) {
                    exists = resultSet.next();
                }
            }
            if (!exists) {
                try (Statement statement = connection.createStatement()) {
                    statement.executeUpdate("CREATE DATABASE \"" + safeName + "\"");
                }
                created = true;
            }
        } catch (Exception exception) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "No se pudo crear la base de datos de la empresa.");
        }

        TenantHandle handle = createHandle(safeName, created);
        handles.put(safeName, handle);
        return handle;
    }

    public void drop(String dbName) {
        if (!TenantNames.isSafeDbName(dbName)) {
            return;
        }
        TenantHandle handle = handles.remove(dbName);
        if (handle != null) {
            handle.dataSource().close();
        }
        core.queryForList("SELECT pg_terminate_backend(pid) FROM pg_stat_activity "
                + "WHERE datname = ? AND pid <> pg_backend_pid()", dbName);
        try (Connection connection = DriverManager.getConnection(adminUrl(), username, password);
                Statement statement = connection.createStatement()) {
            statement.executeUpdate("DROP DATABASE IF EXISTS \"" + dbName + "\"");
        } catch (Exception exception) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "No se pudo borrar la base de datos.");
        }
    }

    private TenantHandle createHandle(String dbName, boolean created) {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(tenantUrl(dbName));
        config.setUsername(username);
        config.setPassword(password);
        config.setMaximumPoolSize(5);
        config.setPoolName("tenant-" + dbName);
        HikariDataSource dataSource = new HikariDataSource(config);

        try (Connection connection = dataSource.getConnection()) {
            Resource schema = resourceLoader.getResource(properties.getTenant().getSchemaLocation());
            ScriptUtils.executeSqlScript(connection, schema);
        } catch (Exception exception) {
            dataSource.close();
            if (created) {
                drop(dbName);
            }
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR,
                    "No se pudo preparar la base de datos de la empresa.");
        }

        return new TenantHandle(dbName, dataSource, new JdbcTemplate(dataSource));
    }

    private String adminUrl() {
        return jdbcUrl(properties.getDb().getAdminDatabase());
    }

    private String tenantUrl(String dbName) {
        return jdbcUrl(dbName);
    }

    private String jdbcUrl(String database) {
        String url = "jdbc:postgresql://" + host + ":" + port + "/" + database;
        if (properties.getDb().isSsl()) {
            url += "?sslmode=require";
        }
        return url;
    }

    @PreDestroy
    public void close() {
        handles.values().forEach(handle -> handle.dataSource().close());
        handles.clear();
    }
}
