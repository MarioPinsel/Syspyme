package com.syspyme.inventory;

import java.math.BigDecimal;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.syspyme.common.ApiException;
import com.syspyme.inventory.InventoryRepository.InventoryRow;
import com.syspyme.inventory.InventoryRepository.ProductRow;
import com.syspyme.inventory.InventoryRepository.ProductView;
import com.syspyme.inventory.dto.AddProductRequest;
import com.syspyme.inventory.dto.CreateProductRequest;
import com.syspyme.inventory.dto.UpdateProductRequest;
import com.syspyme.tenant.TenantDataSourceRegistry.TenantHandle;

@Service
public class InventoryService {

    private final ObjectMapper objectMapper;

    public InventoryService(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public Map<String, Object> create(TenantHandle tenant, CreateProductRequest request) {
        InventoryRepository repository = new InventoryRepository(tenant.jdbc());
        String descriptionJson = toJson(request.description());

        ProductRow existing = repository.findProductByCode(request.code()).orElse(null);
        if (existing != null) {
            throw new ApiException(HttpStatus.CONFLICT, Map.of(
                    "success", false,
                    "message", "El código " + request.code() + " ya está asociado a otro producto.",
                    "data", productMap(existing)));
        }

        List<ProductRow> sameType = repository.findProductsByType(request.type(), descriptionJson);
        if (!sameType.isEmpty() && !sameType.get(0).codigo().equals(request.code())) {
            throw new ApiException(HttpStatus.CONFLICT, Map.of(
                    "success", false,
                    "message", "Ya existe un producto con este tipo y descripción, pero con otro código.",
                    "data", productMap(sameType.get(0))));
        }

        ProductRow product = repository.createProduct(request.type(), descriptionJson,
                request.unitPrice(), request.code());
        repository.addInventory(product.id(), request.quantity());
        return Map.of(
                "success", true,
                "message", "Producto creado correctamente",
                "data", productMap(product));
    }

    public Map<String, Object> add(TenantHandle tenant, AddProductRequest request) {
        InventoryRepository repository = new InventoryRepository(tenant.jdbc());
        ProductRow product = repository.findProductByIdOrCode(request.code())
                .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, Map.of(
                        "error", "No existe ese producto con ese id o con ese codigo")));
        repository.addInventory(product.id(), request.quantity());
        return Map.of("message", "Producto agregado correctamente");
    }

    public Map<String, Object> update(TenantHandle tenant, UpdateProductRequest request) {
        InventoryRepository repository = new InventoryRepository(tenant.jdbc());
        InventoryRow inventory = repository.findInventoryById(request.id())
                .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, Map.of(
                        "success", false,
                        "message", "No existe un registro de inventario con ese ID.")));

        ProductRow product = repository.findProductById(inventory.productId()).orElseThrow();
        List<String> unchanged = new ArrayList<>();
        Map<String, Object> changed = new LinkedHashMap<>();

        if (request.quantity() != null) {
            if (request.quantity() == inventory.cantidad()) {
                unchanged.add("quantity");
            } else {
                repository.updateInventoryQuantity(inventory.id(), request.quantity());
            }
        }

        if (request.code() != null) {
            if (request.code().equals(product.codigo())) {
                unchanged.add("code");
            } else if (repository.findProductByCodeExcept(request.code(), product.id()).isPresent()) {
                throw new ApiException(HttpStatus.CONFLICT, Map.of(
                        "success", false,
                        "message", "Ya existe un producto con ese código."));
            } else {
                changed.put("codigo", request.code());
            }
        }

        String newType = request.type() == null ? product.tipoProducto() : request.type();
        Map<String, Object> currentDescription = fromJson(product.descripcion());
        Map<String, Object> mergedDescription = request.description() == null
                ? currentDescription
                : new LinkedHashMap<>(currentDescription) {{
                    putAll(request.description());
                }};
        String newDescriptionJson = toJson(mergedDescription);

        if (request.type() != null || request.description() != null) {
            boolean typeSame = newType.equals(product.tipoProducto());
            boolean descriptionSame = mergedDescription.equals(currentDescription);

            if (typeSame && descriptionSame) {
                unchanged.add("type");
                unchanged.add("description");
            } else {
                List<ProductRow> duplicates = repository.findProductsByTypeExcept(newType, newDescriptionJson,
                        product.id());
                if (!duplicates.isEmpty()) {
                    throw new ApiException(HttpStatus.CONFLICT, Map.of(
                            "success", false,
                            "message", "Ya existe un producto con ese tipo y descripción."));
                }
                changed.put("tipo_producto", newType);
                changed.put("descripcion", mergedDescription);
            }
        }

        if (request.unitPrice() != null) {
            if (request.unitPrice().compareTo(product.precioUnitario()) == 0) {
                unchanged.add("unitPrice");
            } else {
                changed.put("precio_unitario", request.unitPrice());
            }
        }

        if (!changed.isEmpty()) {
            repository.updateProduct(
                    product.id(),
                    (String) changed.get("codigo"),
                    (String) changed.get("tipo_producto"),
                    changed.containsKey("descripcion") ? newDescriptionJson : null,
                    (BigDecimal) changed.get("precio_unitario"));
            product = repository.findProductById(product.id()).orElseThrow();
        }

        return Map.of(
                "success", true,
                "message", "Actualización completa.",
                "changedFields", changed,
                "unchangedFields", unchanged,
                "updatedProduct", productMap(product));
    }

    public List<Map<String, Object>> getAll(TenantHandle tenant) {
        List<Map<String, Object>> result = new ArrayList<>();
        for (ProductView view : new InventoryRepository(tenant.jdbc()).findAllProducts()) {
            result.add(viewMap(view));
        }
        return result;
    }

    public Map<String, Object> delete(TenantHandle tenant, String id) {
        InventoryRepository repository = new InventoryRepository(tenant.jdbc());
        ProductRow product = repository.findProductByIdOrCode(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, Map.of(
                        "error", "No existe el producto.")));

        repository.deleteInventoryByProduct(product.id());
        if (repository.productHasSales(product.id())) {
            return Map.of(
                    "success", true,
                    "deleted", false,
                    "message", "Inventario vaciado. El producto conserva facturas y no se eliminó.");
        }

        repository.deleteProduct(product.id());
        return Map.of(
                "success", true,
                "deleted", true,
                "message", "Producto eliminado correctamente.");
    }

    private Map<String, Object> productMap(ProductRow product) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", product.id());
        map.put("codigo", product.codigo());
        map.put("tipo", product.tipoProducto());
        map.put("descripcion", fromJson(product.descripcion()));
        map.put("precioUnitario", product.precioUnitario());
        return map;
    }

    private Map<String, Object> viewMap(ProductView view) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("inventoryId", view.inventoryId() == 0 ? null : view.inventoryId());
        map.put("cantidad", view.cantidad());
        map.put("createdAt", view.createdAt() == null ? null
                : view.createdAt().toInstant().atOffset(ZoneOffset.UTC).toString());
        map.put("product", productMap(view.product()));
        return map;
    }

    private String toJson(Map<String, Object> value) {
        try {
            return objectMapper.writeValueAsString(value == null ? Map.of() : value);
        } catch (Exception exception) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Descripción inválida.");
        }
    }

    private Map<String, Object> fromJson(String value) {
        try {
            return objectMapper.readValue(value, new TypeReference<Map<String, Object>>() {
            });
        } catch (Exception exception) {
            return Map.of();
        }
    }
}
