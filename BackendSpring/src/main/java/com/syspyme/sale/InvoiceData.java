package com.syspyme.sale;

import java.math.BigDecimal;
import java.util.List;

public record InvoiceData(
        long receiptId,
        String companyName,
        String companyNit,
        String companyEmail,
        String customerName,
        String customerDocument,
        String customerEmail,
        String customerPhone,
        String sellerName,
        List<Line> lines,
        BigDecimal subTotal,
        BigDecimal taxes,
        BigDecimal total,
        String cufe,
        String firma,
        String paymentMethod,
        String paymentType,
        int creditTerm,
        String date,
        String time) {

    public record Line(
            String code,
            String description,
            String type,
            int units,
            BigDecimal unitPrice,
            BigDecimal total) {
    }
}
