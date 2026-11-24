package com.syspyme.dashboard;

import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.syspyme.security.AuthAttributes;
import com.syspyme.tenant.TenantDataSourceRegistry.TenantHandle;

@RestController
@RequestMapping("/dashboard")
public class DashboardController {

    @GetMapping("/stats")
    public Map<String, Object> stats(@RequestAttribute(AuthAttributes.TENANT) TenantHandle tenant) {
        JdbcTemplate jdbc = tenant.jdbc();
        Integer products = jdbc.queryForObject("SELECT COUNT(*) FROM productos", Integer.class);
        Integer invoices = jdbc.queryForObject("SELECT COUNT(*) FROM facturas", Integer.class);
        return Map.of(
                "products", products == null ? 0 : products,
                "invoices", invoices == null ? 0 : invoices);
    }
}
