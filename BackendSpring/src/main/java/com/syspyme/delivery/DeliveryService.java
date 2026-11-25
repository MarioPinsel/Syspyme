package com.syspyme.delivery;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.syspyme.common.ApiException;
import com.syspyme.delivery.DeliveryRepository.DeliveryRow;
import com.syspyme.delivery.dto.CreateDeliveryRequest;
import com.syspyme.inventory.InventoryRepository;
import com.syspyme.inventory.InventoryRepository.ProductRow;
import com.syspyme.tenant.TenantDataSourceRegistry.TenantHandle;

@Service
public class DeliveryService {

    private static final Set<String> ESTADOS = Set.of("PENDIENTE", "EN_CAMINO", "ENTREGADO");

    public Map<String, Object> create(TenantHandle tenant, CreateDeliveryRequest request) {
        InventoryRepository inventory = new InventoryRepository(tenant.jdbc());
        ProductRow product = inventory.findProductByCode(request.productoCode())
                .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, Map.of(
                        "success", false,
                        "message", "Producto " + request.productoCode() + " no encontrado.")));

        if (inventory.totalStock(product.id()) < request.cantidad()) {
            throw new ApiException(HttpStatus.CONFLICT, Map.of(
                    "success", false,
                    "message", "Stock insuficiente para producto " + request.productoCode()));
        }

        DeliveryRow delivery = new DeliveryRepository(tenant.jdbc()).create(
                request.clienteNombre(),
                request.direccion(),
                request.latitud(),
                request.longitud(),
                request.productoCode(),
                request.cantidad());

        return Map.of(
                "success", true,
                "message", "Domicilio creado correctamente.",
                "data", toMap(delivery));
    }

    public Map<String, Object> getAll(TenantHandle tenant) {
        List<Map<String, Object>> data = new ArrayList<>();
        for (DeliveryRow delivery : new DeliveryRepository(tenant.jdbc()).findAll()) {
            data.add(toMap(delivery));
        }
        return Map.of("success", true, "data", data);
    }

    public Map<String, Object> updateStatus(TenantHandle tenant, long id, String estado) {
        if (!ESTADOS.contains(estado)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, Map.of(
                    "errors", List.of(Map.of("msg", "Estado de domicilio inválido."))));
        }

        DeliveryRepository repository = new DeliveryRepository(tenant.jdbc());
        if (repository.findById(id).isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, Map.of(
                    "success", false,
                    "message", "Domicilio no encontrado."));
        }

        return Map.of(
                "success", true,
                "message", "Estado del domicilio actualizado.",
                "data", toMap(repository.updateStatus(id, estado)));
    }

    private Map<String, Object> toMap(DeliveryRow delivery) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", delivery.id());
        map.put("cliente_nombre", delivery.clienteNombre());
        map.put("direccion", delivery.direccion());
        map.put("latitud", delivery.latitud());
        map.put("longitud", delivery.longitud());
        map.put("producto_codigo", delivery.productoCode());
        map.put("cantidad", delivery.cantidad());
        map.put("estado", delivery.estado());
        map.put("creado_en", delivery.creadoEn() == null ? null : delivery.creadoEn().toString());
        map.put("actualizado_en", delivery.actualizadoEn() == null ? null : delivery.actualizadoEn().toString());
        return map;
    }
}
