package com.syspyme.support;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

import com.syspyme.tenant.TenantDataSourceRegistry;

public abstract class SpringApiTest {

    @LocalServerPort
    protected int port;

    @Autowired
    protected TestRestTemplate rest;

    @Autowired
    protected JdbcTemplate core;

    @Autowired
    protected TenantDataSourceRegistry tenants;

    protected TestApi api;

    @BeforeEach
    void setUpApi() {
        api = new TestApi(rest, port, core, tenants);
    }
}
