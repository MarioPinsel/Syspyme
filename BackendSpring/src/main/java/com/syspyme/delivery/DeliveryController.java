package com.syspyme.delivery;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.syspyme.delivery.dto.CreateDeliveryRequest;
import com.syspyme.delivery.dto.UpdateDeliveryStatusRequest;
import com.syspyme.security.AuthAttributes;
import com.syspyme.tenant.TenantDataSourceRegistry.TenantHandle;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/deliveries")
public class DeliveryController {

    private final DeliveryService deliveryService;

    public DeliveryController(DeliveryService deliveryService) {
        this.deliveryService = deliveryService;
    }

    @GetMapping
    public Map<String, Object> getAll(@RequestAttribute(AuthAttributes.TENANT) TenantHandle tenant) {
        return deliveryService.getAll(tenant);
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> create(
            @RequestAttribute(AuthAttributes.TENANT) TenantHandle tenant,
            @Valid @RequestBody CreateDeliveryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(deliveryService.create(tenant, request));
    }

    @PatchMapping("/{id}/status")
    public Map<String, Object> updateStatus(
            @RequestAttribute(AuthAttributes.TENANT) TenantHandle tenant,
            @PathVariable long id,
            @Valid @RequestBody UpdateDeliveryStatusRequest request) {
        return deliveryService.updateStatus(tenant, id, request.estado());
    }
}
