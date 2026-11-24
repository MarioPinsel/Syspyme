package com.syspyme.customer;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.syspyme.customer.dto.CreateCustomerRequest;
import com.syspyme.customer.dto.UpdateCustomerRequest;
import com.syspyme.security.AuthAttributes;
import com.syspyme.tenant.TenantDataSourceRegistry.TenantHandle;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/customers")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @PostMapping("/createCustomer")
    public ResponseEntity<Map<String, Object>> create(
            @RequestAttribute(AuthAttributes.TENANT) TenantHandle tenant,
            @Valid @RequestBody CreateCustomerRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(customerService.create(tenant, request));
    }

    @GetMapping("/getCustomers")
    public Map<String, Object> getAll(@RequestAttribute(AuthAttributes.TENANT) TenantHandle tenant) {
        return customerService.getAll(tenant);
    }

    @PatchMapping("/updateCustomer")
    public ResponseEntity<Map<String, Object>> update(
            @RequestAttribute(AuthAttributes.TENANT) TenantHandle tenant,
            @Valid @RequestBody UpdateCustomerRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(customerService.update(tenant, request));
    }
}
