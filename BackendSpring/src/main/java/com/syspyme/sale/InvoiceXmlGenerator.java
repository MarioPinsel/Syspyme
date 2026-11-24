package com.syspyme.sale;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.stereotype.Service;

@Service
public class InvoiceXmlGenerator {

    public String generate(InvoiceData data) {
        StringBuilder xml = new StringBuilder();
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<Invoice xmlns=\"urn:oasis:names:specification:ubl:schema:xsd:Invoice-2\" ");
        xml.append("xmlns:cac=\"urn:oasis:names:specification:ubl:schema:xsd:CommonAggregateComponents-2\" ");
        xml.append("xmlns:cbc=\"urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2\" ");
        xml.append("xmlns:ds=\"http://www.w3.org/2000/09/xmldsig#\">\n");

        element(xml, "cbc:ID", "FV" + data.receiptId());
        element(xml, "cbc:IssueDate", data.date());
        element(xml, "cbc:IssueTime", data.time());
        element(xml, "cbc:UUID", data.cufe());
        element(xml, "cbc:StringNumber", money(data.total()) + " PESOS COLOMBIANOS");

        xml.append("  <cac:AccountingSupplierParty>\n");
        element(xml, "cbc:CompanyID", data.companyNit());
        element(xml, "cbc:Name", data.companyName());
        xml.append("    <cac:AccountingContact>\n");
        element(xml, "cbc:Name", data.sellerName());
        element(xml, "cbc:ElectronicMail", data.companyEmail());
        xml.append("    </cac:AccountingContact>\n");
        xml.append("  </cac:AccountingSupplierParty>\n");

        xml.append("  <cac:AccountingCustomerParty>\n");
        element(xml, "cbc:ID", data.customerDocument());
        element(xml, "cbc:Name", data.customerName());
        element(xml, "cbc:Email", data.customerEmail());
        element(xml, "cbc:Phone", data.customerPhone());
        xml.append("  </cac:AccountingCustomerParty>\n");

        xml.append("  <cac:TaxTotal>\n");
        element(xml, "cbc:TaxAmount", money(data.taxes()), "currencyID", "COP");
        xml.append("    <cac:TaxSubtotal>\n");
        element(xml, "cbc:TaxableAmount", money(data.subTotal()), "currencyID", "COP");
        element(xml, "cbc:TaxAmount", money(data.taxes()), "currencyID", "COP");
        xml.append("      <cac:TaxCategory>\n");
        element(xml, "cbc:Percent", "19.00");
        xml.append("        <cac:TaxScheme>\n");
        element(xml, "cbc:ID", "01");
        element(xml, "cbc:Name", "IVA");
        xml.append("        </cac:TaxScheme>\n");
        xml.append("      </cac:TaxCategory>\n");
        xml.append("    </cac:TaxSubtotal>\n");
        xml.append("  </cac:TaxTotal>\n");

        xml.append("  <cac:LegalMonetaryTotal>\n");
        element(xml, "cbc:LineExtensionAmount", money(data.subTotal()), "currencyID", "COP");
        element(xml, "cbc:TaxExclusiveAmount", money(data.subTotal()), "currencyID", "COP");
        element(xml, "cbc:TaxInclusiveAmount", money(data.total()), "currencyID", "COP");
        element(xml, "cbc:PayableAmount", money(data.total()), "currencyID", "COP");
        xml.append("  </cac:LegalMonetaryTotal>\n");

        xml.append("  <cac:PaymentMeans>\n");
        element(xml, "cbc:ID", data.paymentType());
        element(xml, "cbc:PaymentMeansCode", data.paymentMethod());
        xml.append("  </cac:PaymentMeans>\n");
        xml.append("  <cac:PaymentTerms>\n");
        element(xml, "cbc:Note", "Plazo: " + data.creditTerm() + " días");
        xml.append("  </cac:PaymentTerms>\n");

        for (InvoiceData.Line line : data.lines()) {
            xml.append("  <cac:InvoiceLine>\n");
            element(xml, "cbc:ID", line.code());
            element(xml, "cbc:InvoicedQuantity", String.valueOf(line.units()));
            element(xml, "cbc:LineExtensionAmount", money(line.total()), "currencyID", "COP");
            xml.append("    <cac:Item>\n");
            element(xml, "cbc:Description", line.description());
            element(xml, "cbc:Name", line.type());
            xml.append("      <cac:SellersItemIdentification>\n");
            element(xml, "cbc:ID", line.code());
            xml.append("      </cac:SellersItemIdentification>\n");
            xml.append("    </cac:Item>\n");
            xml.append("    <cac:Price>\n");
            element(xml, "cbc:PriceAmount", money(line.unitPrice()), "currencyID", "COP");
            xml.append("    </cac:Price>\n");
            xml.append("  </cac:InvoiceLine>\n");
        }

        xml.append("  <ds:Signature>\n");
        element(xml, "ds:SignatureValue", data.firma());
        element(xml, "ds:TechProvider", "Syspyme");
        element(xml, "ds:Software", "Syspyme");
        element(xml, "ds:SignatureInfoContent",
                "Factura electrónica simulada para fines académicos. Sin validez fiscal ante la DIAN.");
        xml.append("  </ds:Signature>\n");
        xml.append("</Invoice>");
        return xml.toString();
    }

    private void element(StringBuilder xml, String name, String value) {
        element(xml, name, value, null, null);
    }

    private void element(StringBuilder xml, String name, String value, String attribute, String attributeValue) {
        xml.append("  <").append(name);
        if (attribute != null) {
            xml.append(' ').append(attribute).append("=\"").append(escape(attributeValue)).append('"');
        }
        xml.append('>').append(escape(value)).append("</").append(name).append(">\n");
    }

    private String money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}
