package com.syspyme;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.syspyme.sale.InvoiceData;
import com.syspyme.sale.InvoicePdfGenerator;

class InvoicePdfGeneratorTest {

    @Test
    void generatesValidPdfHeader() {
        InvoiceData data = new InvoiceData(
                1,
                "Demo SAS",
                "9001234567",
                "demo@syspyme.local",
                "Cliente Demo",
                "1012345678",
                "cliente.demo@syspyme.local",
                "3001234567",
                "Administrador Demo",
                List.of(new InvoiceData.Line("DEMO001", "Alimento Arroz", "Alimento", 2,
                        new BigDecimal("4500.00"), new BigDecimal("9000.00"))),
                new BigDecimal("9000.00"),
                new BigDecimal("1710.00"),
                new BigDecimal("10710.00"),
                "CUFE-SIMULADO",
                "FIRMA-SIMULADA",
                "EFECTIVO",
                "CONTADO",
                0,
                "2026-11-24",
                "10:00:00.000");

        byte[] pdf = new InvoicePdfGenerator().generate(data);

        assertThat(pdf.length).isGreaterThan(500);
        assertThat(new String(pdf, 0, 4, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF");
    }
}
