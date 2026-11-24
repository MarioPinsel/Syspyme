package com.syspyme.customer;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.syspyme.common.ApiException;
import com.syspyme.customer.CustomerRepository.CustomerRow;
import com.syspyme.customer.dto.CreateCustomerRequest;
import com.syspyme.customer.dto.UpdateCustomerRequest;
import com.syspyme.tenant.TenantDataSourceRegistry.TenantHandle;

@Service
public class CustomerService {

    public Map<String, Object> create(TenantHandle tenant, CreateCustomerRequest request) {
        CustomerRepository repository = new CustomerRepository(tenant.jdbc());
        if (repository.findByDocument(request.document()).isPresent()) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("success", false);
            body.put("message", "El documento " + request.document() + " ya está registrado.");
            body.put("data", repository.findByDocument(request.document()).orElseThrow());
            throw new ApiException(HttpStatus.CONFLICT, body);
        }

        CustomerRow customer = repository.create(request.name(), request.document(), request.phone(), request.email());
        return Map.of(
                "success", true,
                "message", "Cliente registrado correctamente.",
                "data", customer);
    }

    public Map<String, Object> getAll(TenantHandle tenant) {
        List<CustomerRow> customers = new CustomerRepository(tenant.jdbc()).findAll();
        return Map.of("success", true, "data", customers);
    }

    public Map<String, Object> update(TenantHandle tenant, UpdateCustomerRequest request) {
        CustomerRepository repository = new CustomerRepository(tenant.jdbc());
        if (repository.findById(request.id()).isEmpty()) {
            throw new ApiException(HttpStatus.CONFLICT, Map.of(
                    "success", false,
                    "message", "No existe un cliente con ese ID."));
        }
        if (request.name() == null && request.document() == null
                && request.phone() == null && request.email() == null) {
            throw new ApiException(HttpStatus.CONFLICT, Map.of(
                    "success", false,
                    "message", "Debe enviar al menos un campo para actualizar."));
        }

        CustomerRow customer = repository.update(request.id(), request.name(), request.document(),
                request.phone(), request.email());
        return Map.of(
                "success", true,
                "message", "Cliente actualizado correctamente.",
                "data", customer);
    }
}
