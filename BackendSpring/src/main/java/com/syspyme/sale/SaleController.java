package com.syspyme.sale;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.syspyme.sale.dto.CreateSaleRequest;
import com.syspyme.security.AuthAttributes;
import com.syspyme.security.AuthenticatedUser;
import com.syspyme.tenant.TenantDataSourceRegistry.TenantHandle;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/sales")
public class SaleController {

    private final SaleService saleService;

    public SaleController(SaleService saleService) {
        this.saleService = saleService;
    }

    @PostMapping("/createSale")
    public ResponseEntity<Map<String, Object>> create(
            @RequestAttribute(AuthAttributes.USER) AuthenticatedUser user,
            @RequestAttribute(AuthAttributes.TENANT) TenantHandle tenant,
            @Valid @RequestBody CreateSaleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(saleService.create(tenant, user.empresaNombre(), user.correo(), request));
    }

    @GetMapping(value = "/getSale/{id}", produces = MediaType.TEXT_HTML_VALUE)
    public String getSale(
            @RequestAttribute(AuthAttributes.TENANT) TenantHandle tenant,
            @PathVariable long id) {
        return saleService.getSaleHtml(tenant, id);
    }
}
