package com.syspyme.inventory;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.syspyme.inventory.dto.AddProductRequest;
import com.syspyme.inventory.dto.CreateProductRequest;
import com.syspyme.inventory.dto.DeleteProductRequest;
import com.syspyme.inventory.dto.UpdateProductRequest;
import com.syspyme.security.AuthAttributes;
import com.syspyme.tenant.TenantDataSourceRegistry.TenantHandle;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/inventory")
public class InventoryController {

    private final InventoryService inventoryService;

    public InventoryController(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    @PostMapping("/createProduct")
    public ResponseEntity<Map<String, Object>> create(
            @RequestAttribute(AuthAttributes.TENANT) TenantHandle tenant,
            @Valid @RequestBody CreateProductRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(inventoryService.create(tenant, request));
    }

    @PostMapping("/addProduct")
    public ResponseEntity<Map<String, Object>> add(
            @RequestAttribute(AuthAttributes.TENANT) TenantHandle tenant,
            @Valid @RequestBody AddProductRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(inventoryService.add(tenant, request));
    }

    @PatchMapping("/updateProduct")
    public Map<String, Object> update(
            @RequestAttribute(AuthAttributes.TENANT) TenantHandle tenant,
            @Valid @RequestBody UpdateProductRequest request) {
        return inventoryService.update(tenant, request);
    }

    @GetMapping("/getProducts")
    public List<Map<String, Object>> getAll(@RequestAttribute(AuthAttributes.TENANT) TenantHandle tenant) {
        return inventoryService.getAll(tenant);
    }

    @DeleteMapping("/deleteProducts")
    public Map<String, Object> delete(
            @RequestAttribute(AuthAttributes.TENANT) TenantHandle tenant,
            @Valid @RequestBody DeleteProductRequest request) {
        return inventoryService.delete(tenant, request.id());
    }
}
