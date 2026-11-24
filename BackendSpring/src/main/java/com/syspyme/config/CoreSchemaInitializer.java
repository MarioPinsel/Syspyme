package com.syspyme.config;

import java.sql.Connection;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.jdbc.datasource.init.ScriptUtils;
import org.springframework.stereotype.Component;

@Component
public class CoreSchemaInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CoreSchemaInitializer.class);

    private final DataSource dataSource;
    private final ResourceLoader resourceLoader;
    private final AppProperties properties;

    public CoreSchemaInitializer(DataSource dataSource, ResourceLoader resourceLoader, AppProperties properties) {
        this.dataSource = dataSource;
        this.resourceLoader = resourceLoader;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        Resource schema = resourceLoader.getResource(properties.getCore().getSchemaLocation());
        try (Connection connection = dataSource.getConnection()) {
            ScriptUtils.executeSqlScript(connection, schema);
        }
        log.info("Esquema core aplicado correctamente");
    }
}
