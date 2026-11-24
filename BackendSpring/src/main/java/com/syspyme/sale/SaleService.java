package com.syspyme.sale;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.syspyme.common.ApiException;
import com.syspyme.company.CompanyRepository;
import com.syspyme.company.CompanyRepository.CompanyRow;
import com.syspyme.customer.CustomerRepository;
import com.syspyme.customer.CustomerRepository.CustomerRow;
import com.syspyme.inventory.InventoryRepository;
import com.syspyme.inventory.InventoryRepository.InventoryRow;
import com.syspyme.inventory.InventoryRepository.ProductRow;
import com.syspyme.mail.MailService;
import com.syspyme.sale.dto.CreateSaleRequest;
import com.syspyme.sale.dto.SaleItemRequest;
import com.syspyme.tenant.TenantDataSourceRegistry.TenantHandle;
import com.syspyme.user.UserRepository;
import com.syspyme.user.UserRepository.UserRow;

@Service
public class SaleService {

    private static final BigDecimal IVA = new BigDecimal("0.19");
    private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");

    private final CompanyRepository companies;
    private final ObjectMapper objectMapper;
    private final FirmaService firmaService;
    private final CufeService cufeService;
    private final InvoiceXmlGenerator xmlGenerator;
    private final InvoiceHtmlGenerator htmlGenerator;
    private final InvoicePdfGenerator pdfGenerator;
    private final MailService mailService;

    public SaleService(CompanyRepository companies, ObjectMapper objectMapper, FirmaService firmaService,
            CufeService cufeService, InvoiceXmlGenerator xmlGenerator, InvoiceHtmlGenerator htmlGenerator,
            InvoicePdfGenerator pdfGenerator, MailService mailService) {
        this.companies = companies;
        this.objectMapper = objectMapper;
        this.firmaService = firmaService;
        this.cufeService = cufeService;
        this.xmlGenerator = xmlGenerator;
        this.htmlGenerator = htmlGenerator;
        this.pdfGenerator = pdfGenerator;
        this.mailService = mailService;
    }

    public Map<String, Object> create(TenantHandle tenant, String companyName, String correo,
            CreateSaleRequest request) {
        CompanyRow company = companies.findByName(companyName)
                .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, Map.of(
                        "success", false,
                        "message", "Empresa no encontrada.")));

        if (request.creditTerm() != null && request.creditTerm() < 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, Map.of(
                    "errors", List.of(Map.of("msg", "El plazo de crédito debe ser positivo."))));
        }

        TransactionTemplate transaction = new TransactionTemplate(
                new DataSourceTransactionManager(tenant.dataSource()));
        SaleComputation computation = transaction.execute(status ->
                compute(tenant, company, correo, request));

        if (computation == null) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, Map.of(
                    "success", false,
                    "message", "No se pudo procesar la venta."));
        }

        boolean emailSent = true;
        try {
            byte[] pdf = pdfGenerator.generate(computation.invoice());
            mailService.sendInvoiceEmail(computation.customerEmail(), computation.xml(), pdf);
        } catch (Exception exception) {
            emailSent = false;
            org.slf4j.LoggerFactory.getLogger(SaleService.class)
                    .warn("Venta guardada, pero falló el envío de la factura", exception);
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("message", emailSent
                ? "Venta creada exitosamente."
                : "Venta creada, pero no se pudo enviar la factura por correo.");
        response.put("receiptId", computation.receiptId());
        response.put("emailSent", emailSent);
        return response;
    }

    public String getSaleHtml(TenantHandle tenant, long id) {
        String xml = new SalesRepository(tenant.jdbc()).findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, Map.of(
                        "success", false,
                        "message", "Factura no encontrada.")))
                .facturaXml();
        return htmlGenerator.fromXml(xml);
    }

    private SaleComputation compute(TenantHandle tenant, CompanyRow company, String correo,
            CreateSaleRequest request) {
        InventoryRepository inventory = new InventoryRepository(tenant.jdbc());
        CustomerRepository customers = new CustomerRepository(tenant.jdbc());
        UserRepository users = new UserRepository(tenant.jdbc());
        SalesRepository sales = new SalesRepository(tenant.jdbc());

        CustomerRow customer = customers.findByDocument(request.document())
                .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, Map.of(
                        "success", false,
                        "message", "Cliente no encontrado.")));
        UserRow user = users.findByEmail(correo)
                .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, Map.of(
                        "success", false,
                        "message", "Usuario no encontrado.")));

        BigDecimal subTotal = BigDecimal.ZERO;
        List<InvoiceData.Line> lines = new ArrayList<>();
        List<Detail> details = new ArrayList<>();

        for (SaleItemRequest item : request.items()) {
            ProductRow product = inventory.findProductByCode(item.code())
                    .orElseThrow(() -> new ApiException(HttpStatus.CONFLICT, Map.of(
                            "success", false,
                            "message", "Producto " + item.code() + " no encontrado.")));

            if (inventory.totalStock(product.id()) < item.quantity()) {
                throw new ApiException(HttpStatus.CONFLICT, Map.of(
                        "success", false,
                        "message", "Stock insuficiente para producto " + item.code()));
            }

            int remaining = item.quantity();
            List<InventoryRow> batches = inventory.findInventoryByProductId(product.id());
            for (InventoryRow batch : batches) {
                if (remaining <= 0) {
                    break;
                }
                if (batch.cantidad() <= remaining) {
                    inventory.deleteInventoryById(batch.id());
                    remaining -= batch.cantidad();
                } else {
                    inventory.updateInventoryQuantity(batch.id(), batch.cantidad() - remaining);
                    remaining = 0;
                }
            }

            BigDecimal lineTotal = product.precioUnitario()
                    .multiply(BigDecimal.valueOf(item.quantity()))
                    .setScale(2, RoundingMode.HALF_UP);
            subTotal = subTotal.add(lineTotal);

            String description = product.tipoProducto() + " " + descriptionText(product.descripcion());
            lines.add(new InvoiceData.Line(product.codigo(), description, product.tipoProducto(),
                    item.quantity(), product.precioUnitario(), lineTotal));
            details.add(new Detail(product.id(), product.tipoProducto(), description,
                    item.quantity(), product.precioUnitario(), lineTotal));
        }

        subTotal = subTotal.setScale(2, RoundingMode.HALF_UP);
        BigDecimal taxes = subTotal.multiply(IVA).setScale(2, RoundingMode.HALF_UP);
        BigDecimal total = subTotal.add(taxes).setScale(2, RoundingMode.HALF_UP);
        int creditTerm = "CONTADO".equalsIgnoreCase(request.paymentType()) ? 0
                : request.creditTerm() == null ? 0 : request.creditTerm();

        String firma = firmaService.getFirma();
        long receiptId = sales.createReceipt(customer.id(), user.id(), request.paymentMethod(),
                request.paymentType(), subTotal, taxes, creditTerm, total, firma);

        for (Detail detail : details) {
            sales.createDetail(receiptId, detail.productId(), detail.type(),
                    jsonString(detail.description()), detail.units(), detail.unitPrice(), detail.total());
        }

        ZonedDateTime now = ZonedDateTime.now(BOGOTA);
        String date = now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd"));
        String time = now.format(DateTimeFormatter.ofPattern("HH:mm:ss.SSS"));

        String cufe = cufeService.generate(
                "FV" + receiptId,
                date,
                time,
                subTotal.toPlainString(),
                taxes.toPlainString(),
                "0.00",
                "0.00",
                total.toPlainString(),
                company.nit(),
                customer.documento(),
                "CLAVE-TECNICA-PRUEBAS",
                "1");

        InvoiceData invoice = new InvoiceData(
                receiptId,
                company.nombre(),
                company.nit(),
                company.correo(),
                customer.nombre(),
                customer.documento(),
                customer.correo(),
                customer.telefono(),
                user.nombre(),
                lines,
                subTotal,
                taxes,
                total,
                cufe,
                firma,
                request.paymentMethod(),
                request.paymentType(),
                creditTerm,
                date,
                time);

        String xml = xmlGenerator.generate(invoice);
        sales.updateXml(receiptId, cufe, xml);
        return new SaleComputation(receiptId, xml, customer.correo(), invoice);
    }

    private String jsonString(String value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception exception) {
            return "\"\"";
        }
    }

    private String descriptionText(String json) {
        try {
            Map<String, Object> values = objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {
            });
            return String.join(" ", values.values().stream().map(String::valueOf).toList());
        } catch (Exception exception) {
            return "";
        }
    }

    private record Detail(long productId, String type, String description, int units,
            BigDecimal unitPrice, BigDecimal total) {
    }

    private record SaleComputation(long receiptId, String xml, String customerEmail, InvoiceData invoice) {
    }
}
