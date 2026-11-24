package com.syspyme.sale;

import java.io.StringReader;

import javax.xml.parsers.DocumentBuilderFactory;

import org.springframework.stereotype.Service;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

@Service
public class InvoiceHtmlGenerator {

    public String fromXml(String xml) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            Document document = factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
            Element invoice = document.getDocumentElement();

            Element supplier = first(invoice, "cac:AccountingSupplierParty");
            Element contact = first(supplier, "cac:AccountingContact");
            Element customer = first(invoice, "cac:AccountingCustomerParty");
            Element total = first(invoice, "cac:LegalMonetaryTotal");
            Element paymentMeans = first(invoice, "cac:PaymentMeans");
            Element paymentTerms = first(invoice, "cac:PaymentTerms");

            java.math.BigDecimal subTotal = new java.math.BigDecimal(money(text(total, "cbc:TaxExclusiveAmount")));
            java.math.BigDecimal payable = new java.math.BigDecimal(money(text(total, "cbc:PayableAmount")));
            String taxes = payable.subtract(subTotal).setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();

            StringBuilder rows = new StringBuilder();
            NodeList lines = invoice.getElementsByTagName("cac:InvoiceLine");
            for (int i = 0; i < lines.getLength(); i++) {
                Element line = (Element) lines.item(i);
                Element item = first(line, "cac:Item");
                Element price = first(line, "cac:Price");
                rows.append("""
                        <tr>
                          <td>%s</td>
                          <td>%s</td>
                          <td class="right">%s</td>
                          <td class="right">$%s</td>
                          <td class="right">$%s</td>
                        </tr>
                        """.formatted(
                        escape(text(line, "cbc:ID")),
                        escape(text(item, "cbc:Description")),
                        escape(text(line, "cbc:InvoicedQuantity")),
                        money(text(price, "cbc:PriceAmount")),
                        money(text(line, "cbc:LineExtensionAmount"))));
            }

            return """
                    <!DOCTYPE html>
                    <html lang="es">
                    <head>
                      <meta charset="UTF-8">
                      <title>Factura Electrónica</title>
                      <style>
                        body{font-family:Arial,sans-serif;background:#f5f5f5;padding:15px;color:#333}
                        .box{max-width:900px;margin:0 auto;background:white;padding:20px;border-radius:8px}
                        h1{color:#0b3954;font-size:20px;text-align:right}
                        h2{color:#0b3954;font-size:15px;border-bottom:2px solid #0b3954;padding-bottom:4px}
                        table{width:100%%;border-collapse:collapse;margin-top:10px}
                        th,td{border:1px solid #e0e0e0;padding:8px;text-align:left;font-size:12px}
                        th{background:#0b3954;color:white}
                        .right{text-align:right}
                        .grid{display:grid;grid-template-columns:1fr 1fr;gap:12px}
                        .box2{border:1px solid #e0e0e0;border-radius:6px;padding:12px;background:#fafafa}
                        .totals{margin-top:15px;padding:12px;background:#fafafa;border:1px solid #e0e0e0;border-radius:6px}
                        .cufe{font-size:12px;word-break:break-all;color:#666}
                      </style>
                    </head>
                    <body>
                    <div class="box">
                      <h1>Factura Electrónica de Venta<br><small>Representación Impresa</small></h1>
                      <p><strong>Factura N°:</strong> %s &nbsp; <strong>Fecha:</strong> %s &nbsp; <strong>Hora:</strong> %s</p>
                      <div class="grid">
                        <div class="box2">
                          <h2>Emisor</h2>
                          <p><strong>Nombre:</strong> %s</p>
                          <p><strong>NIT:</strong> %s</p>
                          <p><strong>Vendedor:</strong> %s</p>
                          <p><strong>Correo:</strong> %s</p>
                        </div>
                        <div class="box2">
                          <h2>Cliente</h2>
                          <p><strong>Nombre:</strong> %s</p>
                          <p><strong>Documento:</strong> %s</p>
                          <p><strong>Correo:</strong> %s</p>
                          <p><strong>Teléfono:</strong> %s</p>
                        </div>
                      </div>
                      <h2>Detalle de productos</h2>
                      <table>
                        <tr><th>Código</th><th>Descripción</th><th>Cantidad</th><th>Valor unitario</th><th>Total</th></tr>
                        %s
                      </table>
                      <div class="totals">
                        <p><strong>Método de pago:</strong> %s</p>
                        <p><strong>Forma de pago:</strong> %s</p>
                        <p><strong>Plazo:</strong> %s</p>
                        <p><strong>Subtotal:</strong> $%s</p>
                        <p><strong>IVA:</strong> $%s</p>
                        <p><strong>Total:</strong> $%s</p>
                      </div>
                      <h2>CUFE</h2>
                      <p class="cufe">%s</p>
                    </div>
                    </body>
                    </html>
                    """.formatted(
                    escape(text(invoice, "cbc:ID")),
                    escape(text(invoice, "cbc:IssueDate")),
                    escape(text(invoice, "cbc:IssueTime")),
                    escape(text(supplier, "cbc:Name")),
                    escape(text(supplier, "cbc:CompanyID")),
                    escape(text(contact, "cbc:Name")),
                    escape(text(contact, "cbc:ElectronicMail")),
                    escape(text(customer, "cbc:Name")),
                    escape(text(customer, "cbc:ID")),
                    escape(text(customer, "cbc:Email")),
                    escape(text(customer, "cbc:Phone")),
                    rows,
                    escape(text(paymentMeans, "cbc:PaymentMeansCode")),
                    escape(text(paymentMeans, "cbc:ID")),
                    escape(text(paymentTerms, "cbc:Note")),
                    subTotal.toPlainString(),
                    taxes,
                    payable.toPlainString(),
                    escape(text(invoice, "cbc:UUID")));
        } catch (Exception exception) {
            throw new IllegalStateException("No se pudo generar el HTML de la factura", exception);
        }
    }

    private Element first(Element parent, String tag) {
        NodeList nodes = parent.getElementsByTagName(tag);
        return nodes.getLength() == 0 ? null : (Element) nodes.item(0);
    }

    private String text(Element parent, String tag) {
        if (parent == null) {
            return "";
        }
        NodeList nodes = parent.getElementsByTagName(tag);
        if (nodes.getLength() == 0) {
            return "";
        }
        Node node = nodes.item(0);
        return node == null ? "" : node.getTextContent();
    }

    private String money(String value) {
        try {
            return new java.math.BigDecimal(value).setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
        } catch (Exception exception) {
            return "0.00";
        }
    }

    private String escape(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
