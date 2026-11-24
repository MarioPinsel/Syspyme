package com.syspyme.config;

import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private final Jwt jwt = new Jwt();
    private final Code code = new Code();
    private final Mail mail = new Mail();
    private final Cors cors = new Cors();
    private final Db db = new Db();
    private final Tenant tenant = new Tenant();
    private final Core core = new Core();

    public Jwt getJwt() {
        return jwt;
    }

    public Code getCode() {
        return code;
    }

    public Mail getMail() {
        return mail;
    }

    public Cors getCors() {
        return cors;
    }

    public Db getDb() {
        return db;
    }

    public Tenant getTenant() {
        return tenant;
    }

    public Core getCore() {
        return core;
    }

    public static class Jwt {
        private String secret = "dev-secret-syspyme-cambia-esto-1234567890";
        private long expirationMinutes = 1440;

        public String getSecret() {
            return secret;
        }

        public void setSecret(String secret) {
            this.secret = secret;
        }

        public long getExpirationMinutes() {
            return expirationMinutes;
        }

        public void setExpirationMinutes(long expirationMinutes) {
            this.expirationMinutes = expirationMinutes;
        }
    }

    public static class Code {
        private long expirationMinutes = 15;

        public long getExpirationMinutes() {
            return expirationMinutes;
        }

        public void setExpirationMinutes(long expirationMinutes) {
            this.expirationMinutes = expirationMinutes;
        }
    }

    public static class Mail {
        private String transport = "console";
        private String from = "SysPyME <no-reply@syspyme.local>";

        public String getTransport() {
            return transport;
        }

        public void setTransport(String transport) {
            this.transport = transport;
        }

        public String getFrom() {
            return from;
        }

        public void setFrom(String from) {
            this.from = from;
        }
    }

    public static class Cors {
        private List<String> origins = new ArrayList<>(List.of("http://localhost:5173"));

        public List<String> getOrigins() {
            return origins;
        }

        public void setOrigins(List<String> origins) {
            this.origins = origins;
        }
    }

    public static class Db {
        private String adminDatabase = "postgres";
        private boolean ssl = false;

        public String getAdminDatabase() {
            return adminDatabase;
        }

        public void setAdminDatabase(String adminDatabase) {
            this.adminDatabase = adminDatabase;
        }

        public boolean isSsl() {
            return ssl;
        }

        public void setSsl(boolean ssl) {
            this.ssl = ssl;
        }
    }

    public static class Tenant {
        private String schemaLocation = "classpath:db/schema-companies.sql";

        public String getSchemaLocation() {
            return schemaLocation;
        }

        public void setSchemaLocation(String schemaLocation) {
            this.schemaLocation = schemaLocation;
        }
    }

    public static class Core {
        private String schemaLocation = "classpath:db/schema.sql";

        public String getSchemaLocation() {
            return schemaLocation;
        }

        public void setSchemaLocation(String schemaLocation) {
            this.schemaLocation = schemaLocation;
        }
    }
}
