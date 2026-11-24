package com.syspyme.sale;

import java.io.ByteArrayOutputStream;

import org.springframework.stereotype.Service;

import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfWriter;

@Service
public class InvoicePdfGenerator {

    public byte[] generate(InvoiceData data) {
        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            Document document = new Document(PageSize.LETTER, 40, 40, 40, 40);
            PdfWriter.getInstance(document, output);
            document.open();

            Font title = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 18);
            Font bold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10);
            Font normal = FontFactory.getFont(FontFactory.HELVETICA, 10);

            document.add(new Paragraph("Factura Electrónica de Venta", title));
            document.add(new Paragraph("Representación Impresa", normal));
            document.add(new Paragraph(" "));
            document.add(new Paragraph("Factura N°: FV" + data.receiptId(), bold));
            document.add(new Paragraph("Fecha: " + data.date() + "   Hora: " + data.time(), normal));
            document.add(new Paragraph(" "));
            document.add(new Paragraph("Emisor: " + data.companyName(), bold));
            document.add(new Paragraph("NIT: " + data.companyNit(), normal));
            document.add(new Paragraph("Vendedor: " + data.sellerName(), normal));
            document.add(new Paragraph(" "));
            document.add(new Paragraph("Cliente: " + data.customerName(), bold));
            document.add(new Paragraph("Documento: " + data.customerDocument(), normal));
            document.add(new Paragraph("Correo: " + data.customerEmail(), normal));
            document.add(new Paragraph("Teléfono: " + data.customerPhone(), normal));
            document.add(new Paragraph(" "));

            for (InvoiceData.Line line : data.lines()) {
                document.add(new Paragraph(
                        line.code() + " | " + line.description() + " | " + line.units()
                                + " x $" + line.unitPrice().toPlainString() + " = $"
                                + line.total().toPlainString(),
                        normal));
            }

            document.add(new Paragraph(" "));
            document.add(new Paragraph("Subtotal: $" + data.subTotal().toPlainString(), normal));
            document.add(new Paragraph("IVA: $" + data.taxes().toPlainString(), normal));
            document.add(new Paragraph("Total: $" + data.total().toPlainString(), bold));
            document.add(new Paragraph("Método de pago: " + data.paymentMethod(), normal));
            document.add(new Paragraph("Forma de pago: " + data.paymentType(), normal));
            document.add(new Paragraph("Plazo: " + data.creditTerm() + " días", normal));
            document.add(new Paragraph(" "));
            document.add(new Paragraph("CUFE: " + data.cufe(), normal));
            document.add(new Paragraph("Firma: " + data.firma(), normal));
            document.add(new Paragraph(
                    "Factura simulada para fines académicos. Sin validez fiscal ante la DIAN.", normal));

            document.close();
            return output.toByteArray();
        } catch (Exception exception) {
            throw new IllegalStateException("No se pudo generar el PDF de la factura", exception);
        }
    }
}
