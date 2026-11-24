package com.syspyme.sale;

import java.security.MessageDigest;
import java.util.HexFormat;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

@Service
public class FirmaService {

    private final String firma;

    public FirmaService() {
        this.firma = hashLogo();
    }

    public String getFirma() {
        return firma;
    }

    private String hashLogo() {
        try {
            byte[] bytes = new ClassPathResource("static/logo-syspyme.png").getInputStream().readAllBytes();
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            return HexFormat.of().formatHex(digest);
        } catch (Exception exception) {
            return "firma-simulada-syspyme";
        }
    }
}
