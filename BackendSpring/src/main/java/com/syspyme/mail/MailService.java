package com.syspyme.mail;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import com.syspyme.config.AppProperties;

import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final AppProperties properties;
    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final Path outbox = Path.of("tmp", "mail");

    public MailService(AppProperties properties, ObjectProvider<JavaMailSender> mailSenderProvider) {
        this.properties = properties;
        this.mailSenderProvider = mailSenderProvider;
    }

    public void sendVerificationEmail(String to, int code) {
        String html = """
                <!DOCTYPE html>
                <html lang="es">
                <head><meta charset="UTF-8"><title>Verificación SysPyME</title></head>
                <body style="font-family:Arial,sans-serif;background:#f5f7fa;padding:30px">
                  <div style="max-width:600px;margin:0 auto;background:white;padding:30px;border-radius:8px;text-align:center">
                    <h2 style="color:#0b3954">¡Verifica tu cuenta!</h2>
                    <p>Gracias por entrar en <b>SysPyME</b>. Usa este código:</p>
                    <div style="display:inline-block;padding:12px 30px;background:#00c9a7;color:white;font-size:24px;font-weight:bold;border-radius:6px;letter-spacing:2px">%d</div>
                    <p style="color:#777;font-size:13px">El código expira en %d minutos.</p>
                  </div>
                </body>
                </html>
                """.formatted(code, properties.getCode().getExpirationMinutes());

        if (!"smtp".equalsIgnoreCase(properties.getMail().getTransport())) {
            log.info("[mail] Para: {} | Asunto: Verifica tu cuenta en SysPyME | Código: {} | Guardado en {}",
                    to, code, outbox.toAbsolutePath());
        }
        send(to, "🔐 Verifica tu cuenta en SysPyME", html, List.of());
    }

    public void sendInvoiceEmail(String to, String xml, byte[] pdf) {
        byte[] zip = zip(xml, pdf);
        String html = """
                <div style="font-family:Arial,sans-serif;max-width:600px;margin:0 auto">
                  <h2 style="color:#0b3954">Factura Electrónica - SysPyME</h2>
                  <p>Adjuntamos su factura en formato ZIP.</p>
                  <p>El archivo contiene la factura en PDF y XML.</p>
                </div>
                """;

        if (!"smtp".equalsIgnoreCase(properties.getMail().getTransport())) {
            try {
                Files.createDirectories(outbox);
                String base = System.currentTimeMillis() + "-" + to.replaceAll("[^a-zA-Z0-9_.-]", "_");
                Files.write(outbox.resolve(base + ".xml"), xml.getBytes(StandardCharsets.UTF_8));
                Files.write(outbox.resolve(base + ".pdf"), pdf);
                Files.write(outbox.resolve(base + ".zip"), zip);
                log.info("[mail] Para: {} | Asunto: Factura Electrónica - SysPyME | Guardado en {}",
                        to, outbox.toAbsolutePath());
            } catch (Exception exception) {
                log.warn("No se pudo guardar la factura en tmp/mail", exception);
            }
        }

        send(to, "Factura Electrónica - SysPyME", html,
                List.of(new Attachment("Factura.zip", "application/zip", zip)));
    }

    private void send(String to, String subject, String html, List<Attachment> attachments) {
        if (!"smtp".equalsIgnoreCase(properties.getMail().getTransport())) {
            return;
        }

        JavaMailSender sender = mailSenderProvider.getIfAvailable();
        if (sender == null) {
            throw new IllegalStateException("MAIL_TRANSPORT=smtp pero no hay JavaMailSender configurado");
        }

        try {
            MimeMessage message = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
            InternetAddress[] from = InternetAddress.parse(properties.getMail().getFrom());
            helper.setFrom(from[0]);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(html, true);
            for (Attachment attachment : attachments) {
                helper.addAttachment(attachment.name(),
                        new ByteArrayResource(attachment.content()), attachment.contentType());
            }
            sender.send(message);
        } catch (Exception exception) {
            throw new IllegalStateException("No se pudo enviar el correo", exception);
        }
    }

    private byte[] zip(String xml, byte[] pdf) {
        try (ByteArrayOutputStream output = new ByteArrayOutputStream();
                ZipOutputStream zip = new ZipOutputStream(output)) {
            zip.putNextEntry(new ZipEntry("Factura.xml"));
            zip.write(xml.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
            zip.putNextEntry(new ZipEntry("Factura.pdf"));
            zip.write(pdf);
            zip.closeEntry();
            zip.finish();
            return output.toByteArray();
        } catch (Exception exception) {
            throw new IllegalStateException("No se pudo crear el ZIP", exception);
        }
    }

    private record Attachment(String name, String contentType, byte[] content) {
    }
}
